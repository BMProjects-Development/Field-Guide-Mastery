import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { copyFileSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

export function parseVersion(version) {
  const match = /^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?(?:\+([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?$/.exec(version);
  assert(match, `Invalid semantic version: ${version}`);
  assert(!match[4]?.split('.').some(part => /^0\d+$/.test(part)), 'Numeric prerelease identifiers cannot have leading zeros');
  return { core: match.slice(1, 4).map(BigInt), prerelease: Boolean(match[4]) };
}

export function shouldBeLatest(version, releases) {
  const current = parseVersion(version);
  if (current.prerelease) return false;
  return !releases.some(release => {
    if (release.draft || release.prerelease) return false;
    let other;
    try { other = parseVersion(release.tag_name.replace(/^v/, '')); }
    catch { throw new Error(`Cannot compare stable release ${release.tag_name}; use semantic version tags`); }
    if (other.prerelease) return false;
    for (let i = 0; i < 3; i++) {
      if (other.core[i] !== current.core[i]) return other.core[i] > current.core[i];
    }
    return false;
  });
}

export function validateRef(version, ref) {
  if (ref?.startsWith('refs/tags/')) {
    assert.equal(ref, `refs/tags/v${version}`, 'Tag must match mod_version in gradle.properties');
  }
}

export function metadata() {
  const properties = Object.fromEntries(readFileSync('gradle.properties', 'utf8').split(/\r?\n/)
    .filter(line => /^\w+=/.test(line)).map(line => {
      const index = line.indexOf('=');
      return [line.slice(0, index), line.slice(index + 1).trim()];
    }));
  const version = properties.mod_version;
  const { prerelease } = parseVersion(version);
  assert(/^[a-z][a-z0-9_]{1,63}$/.test(properties.mod_id), 'Invalid mod_id');
  validateRef(version, process.env.GITHUB_REF);
  const notes = readFileSync(`changelogs/${version}.md`, 'utf8');
  assert(notes.trim(), `Release notes for ${version} must not be empty`);
  const base = `field-guide-mastery-${version}`;
  return {
    version, prerelease, notes, tag: `v${version}`,
    title: `${properties.mod_name} ${version}`,
    files: [`${base}-fabric.jar`, `${base}-neoforge.jar`],
    commit: execFileSync('git', ['rev-parse', 'HEAD'], { encoding: 'utf8' }).trim(),
  };
}

function digest(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

function stage(meta) {
  mkdirSync('build/release', { recursive: true });
  for (const name of meta.files) {
    const directory = 'distributions';
    copyFileSync(`build/${directory}/${name}`, `build/release/${name}`);
  }
  const checksums = meta.files.map(name => `${digest(readFileSync(`build/release/${name}`))}  ${name}\n`).join('');
  writeFileSync('build/release/SHA256SUMS', checksums);
  console.log(`Staged ${meta.tag}: ${meta.files.join(', ')}`);
}

// Every request fails closed; a failed upload leaves a draft for the next rerun.
export class GitHub {
  constructor(env = process.env) {
    assert(env.GH_TOKEN, 'GH_TOKEN is required');
    assert(env.GITHUB_REPOSITORY, 'GITHUB_REPOSITORY is required');
    this.token = env.GH_TOKEN;
    this.base = `${env.GITHUB_API_URL || 'https://api.github.com'}/repos/${env.GITHUB_REPOSITORY}`;
  }

  async request(method, path, body, optional = false) {
    const binary = Buffer.isBuffer(body);
    const response = await fetch(path.startsWith('https://') ? path : `${this.base}${path}`, {
      method,
      headers: {
        Authorization: `Bearer ${this.token}`,
        Accept: 'application/vnd.github+json',
        'X-GitHub-Api-Version': '2022-11-28',
        'Content-Type': binary ? 'application/octet-stream' : 'application/json',
      },
      body: body === undefined ? undefined : binary ? body : JSON.stringify(body),
      signal: AbortSignal.timeout(120_000),
    });
    if (optional && response.status === 404) return null;
    const text = await response.text();
    assert(response.ok, `GitHub ${method} ${path}: ${response.status} ${text}`);
    return text ? JSON.parse(text) : null;
  }

  async releases() {
    const releases = [];
    for (let page = 1; ; page++) {
      const batch = await this.request('GET', `/releases?per_page=100&page=${page}`);
      releases.push(...batch);
      if (batch.length < 100) return releases;
    }
  }

  async refCommit(ref) {
    let object = (await this.request('GET', `/git/ref/${ref}`)).object;
    while (object.type === 'tag') {
      object = (await this.request('GET', `/git/tags/${object.sha}`)).object;
    }
    assert.equal(object.type, 'commit', 'Ref must resolve to a commit');
    return object.sha;
  }
}

export async function assertFresh(api, meta, event, env) {
  assert.equal(env.GITHUB_EVENT_NAME, 'push', 'Only push events may publish');
  const branch = event.repository.default_branch;
  const ref = env.GITHUB_REF;
  assert(ref === `refs/heads/${branch}` || ref === `refs/tags/${meta.tag}`, 'Only the default branch or matching version tag may publish');
  const remote = await api.refCommit(ref.slice('refs/'.length));
  assert.equal(remote, meta.commit, 'Outdated build: branch or tag has moved; refusing to publish');
}

export async function publish(api, meta, event, env = process.env) {
  // Validate the entire staged set before touching any public release or tag.
  const names = [...meta.files, 'SHA256SUMS'];
  assert.deepEqual(readdirSync('build/release').sort(), [...names].sort(), 'Unexpected or missing release files');
  const files = new Map(names.map(name => [name, readFileSync(`build/release/${name}`)]));
  const checksums = meta.files.map(name => `${digest(files.get(name))}  ${name}\n`).join('');
  assert.equal(files.get('SHA256SUMS').toString(), checksums, 'Release checksum mismatch');
  await assertFresh(api, meta, event, env);
  const releases = await api.releases();
  const existing = releases.find(release => release.tag_name === meta.tag);
  if (existing && !existing.draft && existing.body?.includes('<!-- curseforge:')) {
    for (const [name, bytes] of files) {
      assert(existing.assets.some(asset => asset.name === name && asset.digest === 'sha256:' + digest(bytes)),
        'This version already has CurseForge uploads. Bump mod_version before changing the files.');
    }
    console.log('Existing GitHub release verified');
    return;
  }
  assert(!existing?.immutable, 'This release is immutable; bump mod_version instead');
  const latest = shouldBeLatest(meta.version, releases);
  const payload = {
    tag_name: meta.tag, target_commitish: meta.commit, name: meta.title,
    body: meta.notes, draft: true, prerelease: meta.prerelease,
  };
  const draft = existing
    ? await api.request('PATCH', `/releases/${existing.id}`, payload)
    : await api.request('POST', '/releases', payload);
  assert.equal(draft.draft, true, 'Assets may only be replaced on a draft release');
  // Only this version is replaced. All other releases and tags are untouched.
  for (const asset of draft.assets) {
    await api.request('DELETE', `/releases/assets/${asset.id}`);
  }
  const uploaded = [];
  for (const [name, bytes] of files) {
    const url = `${draft.upload_url.split('{')[0]}?name=${encodeURIComponent(name)}`;
    const asset = await api.request('POST', url, bytes);
    assert.equal(asset.state, 'uploaded', `Upload incomplete: ${name}`);
    assert.equal(asset.size, bytes.length, `Upload size mismatch: ${name}`);
    assert.equal(asset.digest, `sha256:${digest(bytes)}`, `Upload digest mismatch: ${name}`);
    uploaded.push(asset.name);
  }
  assert.deepEqual(uploaded.sort(), [...names].sort(), 'Incomplete release upload');
  await assertFresh(api, meta, event, env);
  const tagPath = `/git/refs/tags/${encodeURIComponent(meta.tag)}`;
  const tag = await api.request('GET', `/git/ref/tags/${encodeURIComponent(meta.tag)}`, undefined, true);
  if (!tag) {
    await api.request('POST', '/git/refs', { ref: `refs/tags/${meta.tag}`, sha: meta.commit });
  } else if (env.GITHUB_REF.startsWith('refs/heads/') && await api.refCommit(`tags/${encodeURIComponent(meta.tag)}`) !== meta.commit) {
    await api.request('PATCH', tagPath, { sha: meta.commit, force: true });
  }
  await assertFresh(api, meta, event, env);
  const release = await api.request('PATCH', `/releases/${draft.id}`, {
    draft: false, make_latest: latest ? 'true' : 'false',
  });
  console.log(`Published ${release.html_url}`);
}

async function main() {
  const meta = metadata();
  switch (process.argv[2]) {
    case 'validate': console.log(`Validated ${meta.tag}`); break;
    case 'stage': stage(meta); break;
    case 'publish': {
      const event = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8'));
      await publish(new GitHub(), meta, event);
      break;
    }
    default: throw new Error('Usage: node .github/scripts/release.mjs validate|stage|publish');
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch(error => { console.error(error.message); process.exitCode = 1; });
}
