import assert from 'node:assert/strict';
import { readFileSync, appendFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { pathToFileURL } from 'node:url';
import { GitHub, assertFresh, metadata } from './release.mjs';

// CurseForge reuses version names across game version types. Verify the Java Edition IDs.
const versionIds = new Map([
  ['1.21.1', 11779], ['Fabric', 7499], ['NeoForge', 10150], ['Client', 9638], ['Server', 9639],
]);

export function description(meta, loader, versions) {
  const gameVersions = ['1.21.1', loader, 'Client', 'Server'].map(name => {
    const id = versionIds.get(name);
    const matches = versions.filter(v => v.name === name).map(v => Number(v.id));
    assert(matches.includes(id), 'Cannot resolve CurseForge version ' + name + ' among IDs ' + matches.join(', '));
    return id;
  });
  const required = ['field-guide'];
  if (loader === 'Fabric') required.push('fabric-api', 'forge-config-api-port');
  const optional = ['recipes-structures-field-guide-addon'];
  if (loader === 'NeoForge') optional.push('kubejs');
  return {
    displayName: meta.title + ' (' + loader + ')',
    gameVersions,
    releaseType: 'release',
    changelogType: 'markdown',
    changelog: meta.notes,
    relations: { projects: [
      ...required.map(slug => ({ slug, type: 'requiredDependency' })),
      ...optional.map(slug => ({ slug, type: 'optionalDependency' })),
    ] },
  };
}

export class RejectedUpload extends Error {}

async function upload(file, bytes, payload) {
  const form = new FormData();
  form.set('metadata', JSON.stringify(payload));
  form.set('file', new Blob([bytes]), file);
  const response = await fetch('https://minecraft.curseforge.com/api/projects/1857971/upload-file', {
    method: 'POST', body: form, redirect: 'error',
    headers: { 'X-Api-Token': process.env.CURSEFORGE_TOKEN },
    signal: AbortSignal.timeout(120000),
  });
  if (response.status === 400) {
    const error = await response.json().catch(() => ({}));
    const message = String(error?.errorMessage || error?.message || error?.error || 'Invalid request')
      .replaceAll(process.env.CURSEFORGE_TOKEN, '[redacted]').replace(/[\r\n]/g, ' ').slice(0, 300);
    throw new RejectedUpload('CurseForge HTTP 400: ' + message);
  }
  assert(response.ok, 'CurseForge upload failed, HTTP ' + response.status);
  const { id } = await response.json();
  assert(Number.isSafeInteger(id) && id > 0, 'Missing CurseForge file ID');
  return id;
}

// Reserve before POST. An interrupted or ambiguous upload must be reconciled before retrying.
export async function uploadOnce(release, file, hash, persist, submit) {
  const prefix = '<!-- curseforge:' + file + ':';
  const existing = release.body.split('\n').find(line => line.startsWith(prefix));
  if (existing) {
    const id = Number(existing.slice(prefix.length).split(':')[1]?.split(' ')[0]);
    assert(existing.startsWith(prefix + hash + ':') && Number.isSafeInteger(id) && id > 0,
      'Pending upload or changed artifact. Check CurseForge before retrying ' + file);
    return id;
  }
  const marker = prefix + hash + ':';
  const body = release.body + '\n\n' + marker;
  await persist(body + 'pending -->');
  let id;
  try {
    id = await submit();
  } catch (error) {
    // A definitive validation rejection did not create a file. Keep ambiguous requests locked.
    if (error instanceof RejectedUpload) await persist(release.body);
    throw error;
  }
  release.body = body + id + ' -->';
  await persist(release.body);
  return id;
}

async function main() {
  const meta = metadata();
  assert(process.env.GITHUB_ACTIONS === 'true' && process.env.CURSEFORGE_TOKEN && !meta.prerelease);
  const api = new GitHub();
  const event = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH));
  const release = await api.request('GET', '/releases/tags/' + meta.tag);
  assert(!release.draft && !release.prerelease && release.tag_name === meta.tag);
  const resume = process.env.GITHUB_EVENT_NAME === 'workflow_dispatch';
  if (resume) {
    assert.equal(process.env.GITHUB_REF, 'refs/heads/' + event.repository.default_branch);
    assert.equal(event.inputs.tag, meta.tag);
    assert.equal(await api.refCommit('heads/' + event.repository.default_branch), meta.commit);
  } else {
    assert.equal(process.env.GITHUB_REF, 'refs/tags/' + meta.tag);
  }
  const response = await fetch('https://minecraft.curseforge.com/api/game/versions', {
    headers: { 'X-Api-Token': process.env.CURSEFORGE_TOKEN }, redirect: 'error', signal: AbortSignal.timeout(30000),
  });
  assert(response.ok, 'CurseForge version lookup failed, HTTP ' + response.status);
  const versions = await response.json();
  const payloads = new Map(['Fabric', 'NeoForge'].map(loader => [loader, description(meta, loader, versions)]));
  for (const file of meta.files) {
    if (resume) {
      assert.equal(await api.refCommit('tags/' + meta.tag), process.env.RELEASE_COMMIT);
    } else await assertFresh(api, meta, event, process.env);
    const bytes = readFileSync('build/release/' + file);
    const hash = createHash('sha256').update(bytes).digest('hex');
    assert(release.assets.some(a => a.name === file && a.digest === 'sha256:' + hash));
    const loader = file.endsWith('-fabric.jar') ? 'Fabric' : 'NeoForge';
    const id = await uploadOnce(release, file, hash,
      body => api.request('PATCH', '/releases/' + release.id, { body }),
      () => upload(file, bytes, payloads.get(loader)));
    const link = 'https://www.curseforge.com/minecraft/mc-mods/field-guide-mastery/files/' + id;
    console.log(loader + ' file ' + id);
    appendFileSync(process.env.GITHUB_STEP_SUMMARY, '- [' + loader + ' file ' + id + '](' + link + ')\n');
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href)
  main().catch(error => { console.error(error.message); process.exitCode = 1; });
