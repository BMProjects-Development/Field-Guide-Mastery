import assert from 'node:assert/strict';
import { readFileSync, appendFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { pathToFileURL } from 'node:url';
import { GitHub, assertFresh, metadata } from './release.mjs';

export function description(meta, loader) {
  const required = ['field-guide'];
  if (loader === 'Fabric') required.push('fabric-api', 'forge-config-api-port');
  const optional = ['recipes-structures-field-guide-addon'];
  if (loader === 'NeoForge') optional.push('kubejs');
  return {
    displayName: meta.title + ' (' + loader + ')',
    gameVersionNames: ['1.21.1', loader],
    releaseType: 'release',
    changelogType: 'markdown',
    changelog: meta.notes,
    relations: { projects: [
      ...required.map(slug => ({ slug, type: 'requiredDependency' })),
      ...optional.map(slug => ({ slug, type: 'optionalDependency' })),
    ] },
  };
}

async function upload(file, bytes, payload) {
  const form = new FormData();
  form.set('metadata', JSON.stringify(payload));
  form.set('file', new Blob([bytes]), file);
  const response = await fetch('https://minecraft.curseforge.com/api/projects/1857971/upload-file', {
    method: 'POST', body: form, redirect: 'error',
    headers: { 'X-Api-Token': process.env.CURSEFORGE_TOKEN },
    signal: AbortSignal.timeout(120000),
  });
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
  const id = await submit();
  release.body = body + id + ' -->';
  await persist(release.body);
  return id;
}

async function main() {
  const meta = metadata();
  assert(process.env.GITHUB_ACTIONS === 'true' && process.env.CURSEFORGE_TOKEN && !meta.prerelease);
  assert.equal(process.env.GITHUB_REF, 'refs/tags/' + meta.tag);
  const api = new GitHub();
  const event = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH));
  const release = await api.request('GET', '/releases/tags/' + meta.tag);
  assert(!release.draft);
  for (const file of meta.files) {
    await assertFresh(api, meta, event, process.env);
    const bytes = readFileSync('build/release/' + file);
    const hash = createHash('sha256').update(bytes).digest('hex');
    assert(release.assets.some(a => a.name === file && a.digest === 'sha256:' + hash));
    const loader = file.endsWith('-fabric.jar') ? 'Fabric' : 'NeoForge';
    const id = await uploadOnce(release, file, hash,
      body => api.request('PATCH', '/releases/' + release.id, { body }),
      () => upload(file, bytes, description(meta, loader)));
    const link = 'https://www.curseforge.com/minecraft/mc-mods/field-guide-mastery/files/' + id;
    console.log(loader + ' file ' + id);
    appendFileSync(process.env.GITHUB_STEP_SUMMARY, '- [' + loader + ' file ' + id + '](' + link + ')\n');
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href)
  main().catch(error => { console.error(error.message); process.exitCode = 1; });
