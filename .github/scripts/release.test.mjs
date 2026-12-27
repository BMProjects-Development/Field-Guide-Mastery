import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { afterEach, beforeEach, test } from 'node:test';
import { assertFresh, GitHub, parseVersion, publish, shouldBeLatest, validateRef } from './release.mjs';

const root = process.cwd();
const meta = {
  version: '1.2.3', tag: 'v1.2.3', title: 'Test 1.2.3', notes: 'Version notes',
  commit: 'tested-commit', prerelease: false,
  files: ['mod-1.2.3-fabric.jar', 'mod-1.2.3-neoforge.jar'],
};
const event = { repository: { default_branch: 'main' } };
const env = { GITHUB_EVENT_NAME: 'push', GITHUB_REF: 'refs/heads/main' };
let directory;

beforeEach(() => {
  mkdirSync('build/automation-tests', { recursive: true });
  directory = mkdtempSync(resolve('build/automation-tests/run-'));
  process.chdir(directory);
  mkdirSync('build/release', { recursive: true });
  const bytes = Buffer.from('tested artifact');
  const hash = createHash('sha256').update(bytes).digest('hex');
  for (const name of meta.files) writeFileSync(`build/release/${name}`, bytes);
  writeFileSync('build/release/SHA256SUMS', meta.files.map(name => `${hash}  ${name}\n`).join(''));
});

afterEach(() => {
  process.chdir(root);
  rmSync(directory, { recursive: true, force: true });
});

function fakeApi(options = {}) {
  const calls = [];
  let reads = 0;
  return {
    calls,
    async releases() { return options.releases || []; },
    async refCommit(ref) {
      if (ref.startsWith('tags/')) return options.tagCommit || 'previous-commit';
      reads++;
      return options.stale || (options.becomesStale && reads > 1) ? 'newer-commit' : meta.commit;
    },
    async request(method, path, body) {
      calls.push({ method, path, body });
      if (path.startsWith('/git/ref/')) return options.tagExists ? { object: {} } : null;
      if (path.startsWith('https://uploads.example/')) {
        if (options.failUpload) throw new Error('Upload failed');
        return {
          name: new URL(path).searchParams.get('name'), state: 'uploaded', size: body.length,
          digest: `sha256:${createHash('sha256').update(body).digest('hex')}`,
        };
      }
      return {
        id: 42, draft: true, assets: options.assets || [],
        upload_url: 'https://uploads.example/42/assets{?name,label}', html_url: 'https://example/release',
      };
    },
  };
}

test('semantic versions identify prereleases independently of build metadata', () => {
  assert.equal(parseVersion('1.2.3-alpha.1+build-2').prerelease, true);
  assert.equal(parseVersion('1.2.3+build-2').prerelease, false);
  for (const version of ['01.2.3', '1.2', '1.2.3-alpha.01', '../1.2.3']) {
    assert.throws(() => parseVersion(version));
  }
});

test('tag must exactly match the build version', () => {
  validateRef('1.2.3', 'refs/tags/v1.2.3');
  validateRef('1.2.3', 'refs/heads/main');
  assert.throws(() => validateRef('1.2.3', 'refs/tags/v1.2.4'));
});

test('latest uses numeric version precedence and never promotes prereleases or older versions', () => {
  const releases = [{ tag_name: 'v1.10.0' }];
  assert.equal(shouldBeLatest('1.9.0', releases), false);
  assert.equal(shouldBeLatest('1.10.0', releases), true);
  assert.equal(shouldBeLatest('2.0.0-alpha.1', releases), false);
  assert.equal(shouldBeLatest('2.0.0', releases), true);
  assert.equal(shouldBeLatest('1.0.0', [{ tag_name: 'v9.0.0', draft: true }]), true);
  assert.equal(shouldBeLatest('1.0.0', [{ tag_name: 'v9.0.0-beta.1', prerelease: true }]), true);
});

test('outdated builds and untrusted events fail before any release mutation', async () => {
  const api = fakeApi({ stale: true });
  await assert.rejects(publish(api, meta, event, env), /Outdated build/);
  assert.deepEqual(api.calls, []);
  await assert.rejects(assertFresh(api, meta, event, { ...env, GITHUB_EVENT_NAME: 'pull_request' }));
  await assert.rejects(assertFresh(api, meta, event, { ...env, GITHUB_REF: 'refs/heads/feature' }));
});

test('matching version tag can publish without moving its tag', async () => {
  const api = fakeApi({ tagExists: true, tagCommit: meta.commit });
  await publish(api, meta, event, { ...env, GITHUB_REF: `refs/tags/${meta.tag}` });
  assert(!api.calls.some(call => call.method === 'PATCH' && call.path.startsWith('/git/refs/')));
});

test('fresh default branch uploads every file to a draft before moving its version tag and publishing', async () => {
  const api = fakeApi({
    releases: [{ id: 42, tag_name: meta.tag }, { id: 99, tag_name: 'v1.0.0' }],
    tagExists: true, assets: [{ id: 7 }],
  });
  await publish(api, meta, event, env);
  assert.equal(api.calls[0].path, '/releases/42');
  assert.equal(api.calls[0].body.draft, true);
  assert(api.calls.some(call => call.method === 'DELETE' && call.path === '/releases/assets/7'));
  const uploads = api.calls.filter(call => call.path.startsWith('https://uploads.example/'));
  assert.equal(uploads.length, 3);
  const tagIndex = api.calls.findIndex(call => call.method === 'PATCH' && call.path === '/git/refs/tags/v1.2.3');
  assert(tagIndex > api.calls.lastIndexOf(uploads.at(-1)));
  assert.deepEqual(api.calls[tagIndex].body, { sha: meta.commit, force: true });
  assert.deepEqual(api.calls.at(-1).body, { draft: false, make_latest: 'true' });
  assert(!api.calls.some(call => call.path.includes('/releases/99')));
});

test('failed upload or a branch advancing during upload leaves the release as a draft', async () => {
  for (const options of [{ failUpload: true }, { becomesStale: true }]) {
    const api = fakeApi(options);
    await assert.rejects(publish(api, meta, event, env));
    assert(!api.calls.some(call => call.body?.draft === false));
    assert(!api.calls.some(call => call.path === '/git/refs'));
  }
});

test('new versions create their own release and tag', async () => {
  const api = fakeApi({ releases: [{ id: 99, tag_name: 'v1.0.0' }] });
  await publish(api, meta, event, env);
  assert.equal(api.calls[0].method, 'POST');
  assert.equal(api.calls[0].path, '/releases');
  const tag = api.calls.find(call => call.path === '/git/refs');
  assert.deepEqual(tag.body, { ref: 'refs/tags/v1.2.3', sha: meta.commit });
  assert(!api.calls.some(call => call.path.includes('/releases/99')));
});

test('publishing an older stable version preserves the newer latest release', async () => {
  const api = fakeApi({ releases: [{ id: 99, tag_name: 'v2.0.0' }] });
  await publish(api, meta, event, env);
  assert.equal(api.calls.at(-1).body.make_latest, 'false');
});

test('immutable releases fail without changing releases or tags', async () => {
  const api = fakeApi({ releases: [{ id: 42, tag_name: meta.tag, immutable: true }] });
  await assert.rejects(publish(api, meta, event, env), /immutable/);
  assert.deepEqual(api.calls, []);
});

test('corrupt or extra staged artifacts are rejected before network access', async () => {
  const api = fakeApi();
  writeFileSync(`build/release/${meta.files[0]}`, 'corrupt');
  await assert.rejects(publish(api, meta, event, env), /checksum mismatch/);
  writeFileSync('build/release/other-version.jar', 'unexpected');
  await assert.rejects(publish(api, meta, event, env), /Unexpected or missing/);
  assert.deepEqual(api.calls, []);
});

test('annotated tags resolve to the tested commit', async () => {
  const api = new GitHub({ GH_TOKEN: 'test', GITHUB_REPOSITORY: 'test/repo' });
  api.request = async (method, path) => path.startsWith('/git/ref/')
    ? { object: { type: 'tag', sha: 'annotation' } }
    : { object: { type: 'commit', sha: meta.commit } };
  assert.equal(await api.refCommit('tags/v1.2.3'), meta.commit);
});

import { description, RejectedUpload, uploadOnce } from './curseforge.mjs';

test('CurseForge attaches the correct loader and dependencies', () => {
  const versions = [
    { name: '1.21.1', id: 11779 }, { name: 'Fabric', id: 7499 }, { name: 'NeoForge', id: 10150 },
    { name: '1.21.1', id: 11 }, { name: 'Client', id: 9638 }, { name: 'Server', id: 9639 },
  ];
  for (const loader of ['Fabric', 'NeoForge']) {
    const data = description(meta, loader, versions);
    assert.deepEqual(data.gameVersions, [11779, loader === 'Fabric' ? 7499 : 10150, 9638, 9639]);
    assert.equal(data.releaseType, 'release');
    const required = data.relations.projects.filter(p => p.type === 'requiredDependency').map(p => p.slug);
    assert.deepEqual(required, loader === 'Fabric' ? ['field-guide', 'fabric-api', 'forge-config-api-port'] : ['field-guide']);
  }
  assert.throws(() => description(meta, 'Fabric', versions.slice(1)), /Cannot resolve/);
  assert.throws(() => description(meta, 'Fabric', versions.slice(0, -1)), /Cannot resolve/);
});

test('validation failure releases only the rejected upload reservation', async () => {
  const previous = 'notes\n\n<!-- curseforge:fabric.jar:abc:12345 -->';
  let body = previous;
  const persist = async value => { body = value; };
  await assert.rejects(uploadOnce({ body }, 'neo.jar', 'xyz', persist, async () => {
    throw new RejectedUpload('HTTP 400');
  }), RejectedUpload);
  assert.equal(body, previous);
  assert.equal(await uploadOnce({ body }, 'neo.jar', 'xyz', persist, async () => 12346), 12346);
});

test('completed and interrupted requests are never posted twice', async () => {
  let body = 'notes', calls = 0;
  const persist = async value => { body = value; };
  const submit = async () => { calls++; return 12345; };
  assert.equal(await uploadOnce({ body }, 'fabric.jar', 'abc', persist, submit), 12345);
  assert.equal(await uploadOnce({ body }, 'fabric.jar', 'abc', persist, submit), 12345);
  await assert.rejects(uploadOnce({ body }, 'neo.jar', 'xyz', persist, async () => { throw Error('timeout'); }));
  await assert.rejects(uploadOnce({ body }, 'neo.jar', 'xyz', persist, submit), /Pending/);
  await assert.rejects(uploadOnce({ body }, 'fabric.jar', 'changed', persist, submit), /changed/);
  assert.equal(calls, 1);
});
