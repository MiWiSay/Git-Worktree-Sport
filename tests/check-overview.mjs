import assert from 'node:assert/strict';
import fs from 'node:fs';
import { spawnSync } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const descriptor = fs.readFileSync(path.join(root, 'src/main/resources/META-INF/plugin.xml'), 'utf8').replace(/\r\n/g, '\n');
const embedded = descriptor.match(/<description><!\[CDATA\[\s*([\s\S]*?)\s*\]\]><\/description>/)?.[1];
assert(embedded?.trim(), 'Plugin descriptor contains an Overview description');
assert(!descriptor.includes('example.invalid'), 'Placeholder vendor contact removed');
assert(descriptor.includes('<id>com.miwi.talkinas.gitworktree</id>'), 'Existing Marketplace plugin identity remains stable');
const releaseVersion = descriptor.match(/<version>([^<]+)<\/version>/)[1];
assert(descriptor.includes(`<h3>${releaseVersion}</h3>`), 'Release has change notes');
const buildScript = fs.readFileSync(path.join(root, 'build.gradle.kts'), 'utf8');
assert(buildScript.includes(`version = "${releaseVersion}"`), 'Build and descriptor versions match');
for (const readmeFile of ['README.md', 'README.zh-CN.md']) {
  const readme = fs.readFileSync(path.join(root, readmeFile), 'utf8');
  // README is maintained independently on GitHub; preserve its chosen download version and media URLs.
  const download = readme.match(/\]\((outputs\/Git%20Worktree%20Sport-[^)]+\.zip)\)/)?.[1];
  assert(download, 'README includes a plugin download');
  const relative = decodeURIComponent(download);
  // A local cleanup of old installers must not invalidate a link to a committed artifact.
  const availableInHead = !fs.existsSync(path.join(root, relative)) &&
    spawnSync('git', ['cat-file', '-e', `HEAD:${relative}`], { cwd: root }).status === 0;
  assert(fs.existsSync(path.join(root, relative)) || availableInHead, 'README download target remains available');
  assert(readme.includes('https://plugins.jetbrains.com/plugin/35384-git-worktree-sport'), 'README includes Marketplace destination');
}
const overviewRoot = path.join(root, 'docs/overview');
const descriptionPath = path.join(overviewRoot, 'description.html');
const guidePath = path.join(overviewRoot, 'index.html');
let overviewChecksAvailable = false;
if (fs.existsSync(descriptionPath)) {
  overviewChecksAvailable = true;
  const description = fs.readFileSync(descriptionPath, 'utf8').replace(/\r\n/g, '\n');
  assert.equal(embedded.trim(), description.trim(), 'Packaged description matches maintained English source');
  assert(!/[\u3400-\u9fff]/.test(description), 'Default Overview does not concatenate localized descriptions');
  assert(!/<(?:script|iframe|select|button)\b/i.test(description), 'Marketplace description uses static HTML');
  assert(!/file:|localhost|127\.0\.0\.1|C:\\|D:\\|\.\.\/|example\.invalid/.test(description), 'No machine-specific paths in listing copy');
  assert(/Parallel mode/.test(description) && /sync-git\//.test(description), 'Marketplace Overview explains the configurable parallel branch prefix');
  assert(/checked out in multiple worktrees/i.test(description), 'Marketplace Overview explains Git branch occupancy for parallel worktrees');
}
if (fs.existsSync(guidePath)) {
  overviewChecksAvailable = true;
  const guide = fs.readFileSync(guidePath, 'utf8');
  const refs = [...guide.matchAll(/<img\b[^>]*src="([^"]+)"/g)].map(match => match[1]);
  assert.equal(refs.length, 8, 'Seven screenshots and the approved banner are illustrated');
  for (const ref of refs) {
    assert(!path.isAbsolute(ref) && !ref.includes('..'), 'Guide image is portable');
    const asset = path.join(path.dirname(guidePath), ref);
    assert(fs.statSync(asset).size > 1000, `Image is present: ${ref}`);
    assert(fs.readFileSync(asset).subarray(0, 8).equals(Buffer.from([137,80,78,71,13,10,26,10])), `Valid PNG signature: ${ref}`);
  }
  for (const [, target] of guide.matchAll(/href="#([^\"]+)"/g)) {
    assert(guide.includes(`id="${target}"`), `Guide navigation anchor exists: ${target}`);
  }
  assert(!guide.includes('banner-candidate'), 'Unapproved AI candidate is not integrated');
  assert(/Parallel mode/.test(guide) && /sync-git\//.test(guide), 'Guide explains parallel worktree creation');
  assert(/checked out in multiple worktrees/i.test(guide), 'Guide tells users to open the worktree path instead of switching branches');
}
const manifest = JSON.parse(fs.readFileSync(path.join(root, 'src/main/resources/i18n/languages.json'), 'utf8'));
assert.equal(Object.keys(manifest).length, 11, 'Documentation pack count matches runtime catalog');
console.log(overviewChecksAvailable
  ? 'PASS: plugin descriptor, English Overview sources, seven portable screenshots, approved banner, navigation and language count'
  : 'PASS: plugin descriptor and language count; local-only Overview sources are absent and their checks were skipped');
