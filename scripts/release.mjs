#!/usr/bin/env node
// Release helper: bump version files, update README size, generate release notes.
// Usage:
//   node scripts/release.mjs bump <patch|minor|major>
//   node scripts/release.mjs finalize <apk-path>
//   node scripts/release.mjs notes <version> <version-code> <apk-path> <output-file>
import fs from 'node:fs';
import path from 'node:path';
import {execFileSync} from 'node:child_process';

const root = process.cwd();
const p = (...parts) => path.join(root, ...parts);
const read = f => fs.readFileSync(f, 'utf8');
const write = (f, s) => fs.writeFileSync(f, s);

function versionParts(v) {
  const m = /^(\d+)\.(\d+)\.(\d+)$/.exec(String(v || '').trim());
  if (!m) throw new Error(`Invalid version: ${v}`);
  return m.slice(1).map(Number);
}

function bumpVersion(current, bump) {
  const [major, minor, patch] = versionParts(current);
  if (bump === 'major') return `${major + 1}.0.0`;
  if (bump === 'minor') return `${major}.${minor + 1}.0`;
  if (bump === 'patch') return `${major}.${minor}.${patch + 1}`;
  throw new Error(`Unknown bump type: ${bump}. Use patch, minor or major.`);
}

function setOutput(values) {
  const lines = Object.entries(values).map(([k, v]) => `${k}=${v}`).join('\n') + '\n';
  for (const [k, v] of Object.entries(values)) console.log(`${k}=${v}`);
  if (process.env.GITHUB_OUTPUT) fs.appendFileSync(process.env.GITHUB_OUTPUT, lines);
}

function updateReadmeVersion(version, code) {
  const file = p('README.md');
  let s = read(file);
  const before = s;
  s = s.replace(/alt="Version [^"]+"/g, `alt="Version ${version}"`);
  s = s.replace(/badge\/version-\d+\.\d+\.\d+-/g, `badge/version-${version}-`);
  s = s.replace(/Current version: \*\*\d+\.\d+\.\d+\*\* \(versionCode \d+\)/g,
    `Current version: **${version}** (versionCode ${code})`);
  if (s !== before) write(file, s);
}

function updateReadmeSize(apkPath) {
  const file = p('README.md');
  const bytes = fs.statSync(apkPath).size;
  const mb = (bytes / 1000000).toFixed(1);
  let s = read(file);
  const before = s;
  s = s.replace(/alt="APK [\d.]+ MB"/g, `alt="APK ${mb} MB"`);
  s = s.replace(/badge\/APK-[\d.]+%20MB-/g, `badge/APK-${mb}%20MB-`);
  s = s.replace(/(Current version: \*\*[^*]+\*\* \(versionCode \d+\) · APK ~)[\d.]+ MB/g,
    `$1${mb} MB`);
  if (s !== before) write(file, s);
  return {bytes, mb};
}

function cmdBump(bump) {
  const pkgFile = p('package.json');
  const pkg = JSON.parse(read(pkgFile));
  const current = pkg.version;
  const version = bumpVersion(current, bump);
  pkg.version = version;
  write(pkgFile, JSON.stringify(pkg, null, 2) + '\n');

  const lockFile = p('package-lock.json');
  if (fs.existsSync(lockFile)) {
    const lock = JSON.parse(read(lockFile));
    lock.version = version;
    if (lock.packages && lock.packages['']) lock.packages[''].version = version;
    write(lockFile, JSON.stringify(lock, null, 2) + '\n');
  }

  const gradleFile = p('android', 'app', 'build.gradle');
  let gradle = read(gradleFile);
  const cm = /versionCode\s+(\d+)/.exec(gradle);
  const code = cm ? Number(cm[1]) + 1 : 1;
  gradle = gradle.replace(/versionCode\s+\d+/, `versionCode ${code}`);
  gradle = gradle.replace(/versionName\s+"[^"]*"/, `versionName "${version}"`);
  write(gradleFile, gradle);

  updateReadmeVersion(version, code);
  setOutput({version, code, previous_version: current, bump});
}

function cmdFinalize(apkPath) {
  const {bytes, mb} = updateReadmeSize(apkPath);
  setOutput({apk_size: bytes, apk_mb: mb});
}

function git(args) {
  try {
    return execFileSync('git', args, {cwd: root, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe']}).trim();
  } catch {
    return '';
  }
}

function cmdNotes(version, code, apkPath, outFile) {
  const bytes = fs.statSync(apkPath).size;
  const apkName = path.basename(apkPath);
  const mb = (bytes / 1000000).toFixed(1);
  const prev = git(['describe', '--tags', '--abbrev=0', '--match', 'v*']);
  let log;
  if (prev) {
    log = git(['log', `${prev}..HEAD`, '--pretty=format:%s']);
  } else {
    log = git(['log', '-n', '20', '--pretty=format:%s']);
  }
  const commits = log.split('\n').map(s => s.trim())
    .filter(s => s && !/^chore\(release\):/i.test(s))
    .map(s => `- ${s}`);
  const repo = process.env.GITHUB_REPOSITORY || 'AlmarezIT/PocketIDE';
  const lines = [
    `**Pocket Code v${version}** (versionCode ${code}) · Android 5.1+ · APK ${mb} MB`,
    '',
    "### What's changed",
    '',
    commits.length ? commits.join('\n') : '- Maintenance release',
    '',
    '### Install',
    '',
    `1. Download \`${apkName}\` below.`,
    '2. Open it on your Android device and allow installs from unknown sources if asked.',
    '',
    `**Full changelog:** https://github.com/${repo}/releases/tag/v${version}`
  ];
  if (prev) {
    lines.push(`**Compare:** https://github.com/${repo}/compare/${prev}...v${version}`);
  }
  write(path.resolve(root, outFile), lines.join('\n') + '\n');
  console.log(`Release notes written to ${outFile} (${commits.length} commits)`);
}

const [cmd, ...args] = process.argv.slice(2);
switch (cmd) {
  case 'bump':
    cmdBump(args[0] || 'patch');
    break;
  case 'finalize':
    if (!args[0]) throw new Error('APK path required');
    cmdFinalize(path.resolve(root, args[0]));
    break;
  case 'notes':
    cmdNotes(args[0], args[1], path.resolve(root, args[2]), args[3] || 'release-notes.md');
    break;
  default:
    console.error('Usage: release.mjs bump <patch|minor|major> | finalize <apk> | notes <version> <code> <apk> <out>');
    process.exit(1);
}
