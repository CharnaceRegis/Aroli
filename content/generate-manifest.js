#!/usr/bin/env node
// Builds manifest.json from the files in audio/ and images/ (no dependencies).
// Usage: node generate-manifest.js [contentDir]
const fs = require('fs');
const path = require('path');

const AUDIO_EXTENSIONS = ['.mp3', '.ogg', '.m4a', '.wav'];
const IMAGE_EXTENSIONS = ['.png', '.jpg', '.jpeg', '.webp'];
// These characters would be read as URL syntax by the app
const UNSAFE_CHARS = /[#?%]/;

const contentDir = path.resolve(process.argv[2] || __dirname);
const manifestPath = path.join(contentDir, 'manifest.json');

function listFiles(dirName, extensions) {
    const dir = path.join(contentDir, dirName);
    if (!fs.existsSync(dir)) return [];
    return fs.readdirSync(dir)
        .filter(name => !name.startsWith('.') && extensions.includes(path.extname(name).toLowerCase()))
        // macOS may return decomposed accents; keep the form git stores
        .map(name => name.normalize('NFC'))
        .sort((a, b) => a.localeCompare(b, 'fr', { numeric: true }));
}

const baseName = file => path.basename(file, path.extname(file));

const audioFiles = listFiles('audio', AUDIO_EXTENSIONS);
// Refuse to empty an existing manifest because of a wrong folder
if (audioFiles.length === 0) {
    console.error(`No audio file found in ${path.join(contentDir, 'audio')}, nothing written.`);
    process.exit(1);
}

// An unreadable manifest throws here, so it is never overwritten
const manifest = fs.existsSync(manifestPath)
    ? JSON.parse(fs.readFileSync(manifestPath, 'utf8'))
    : { appVersion: '1.0', stories: [] };

const images = new Map(listFiles('images', IMAGE_EXTENSIONS).map(file => [baseName(file), file]));
const existing = new Map(manifest.stories.map(story => [story.audioFile.normalize('NFC'), story]));

// Known stories keep their order and their hand-edited fields
const stories = manifest.stories.filter(story => audioFiles.includes(story.audioFile.normalize('NFC')));
const ids = new Set(stories.map(story => story.id));
let added = 0;

for (const file of audioFiles) {
    if (UNSAFE_CHARS.test(file)) {
        console.warn(`Rename this file (# ? % are not supported): ${file}`);
        continue;
    }
    if (existing.has(file)) continue;
    // Two files with the same base name must not share an id (used as cache key)
    const id = ids.has(baseName(file)) ? file : baseName(file);
    ids.add(id);
    stories.push({
        id,
        title: baseName(file).replace(/[_-]+/g, ' ').trim(),
        audioFile: file,
        language: 'fr'
    });
    added++;
}

for (const story of stories) {
    const image = images.get(baseName(story.audioFile.normalize('NFC')));
    const hasImage = story.imageFile && fs.existsSync(path.join(contentDir, 'images', story.imageFile));
    if (!hasImage && image && !UNSAFE_CHARS.test(image)) story.imageFile = image;
}

for (const story of manifest.stories) {
    if (!audioFiles.includes(story.audioFile.normalize('NFC'))) {
        console.warn(`Removed (audio file missing): ${story.title}`);
    }
}

fs.writeFileSync(manifestPath, JSON.stringify({ ...manifest, stories }, null, 2) + '\n');
console.log(`${manifestPath}: ${stories.length} stories (${added} new).`);
