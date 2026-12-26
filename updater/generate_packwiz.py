import os, hashlib, urllib.request, json

REPO = r'C:\Users\imonh\.gemini\antigravity\scratch\Exodus'
CLIENT = os.path.join(REPO, 'client')
UPDATER = os.path.join(REPO, 'updater')
os.makedirs(UPDATER, exist_ok=True)

MUSIC_REL_PATH = 'mods/music-and-melody-21.1-r4.3-neoforge-cf.jar'
MUSIC_URL = 'https://github.com/Arresok/Exodus/releases/download/v1.0.0/music-and-melody-21.1-r4.3-neoforge-cf.jar'
MUSIC_META_REL = 'mods/music-and-melody.pw.toml'

def sha256_file(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()

def toml_escape(s):
    return s.replace('\\', '\\\\').replace('"', '\\"')

# 1. Generate metafile for music-and-melody (exceeds GitHub 100 MB git limit, hosted in v1.0.0 Release)
music_abs = os.path.join(CLIENT, MUSIC_REL_PATH.replace('/', os.sep))
if os.path.exists(music_abs):
    music_hash = sha256_file(music_abs)
    meta_content = f'''name = "Music and Melody"
filename = "music-and-melody-21.1-r4.3-neoforge-cf.jar"
side = "client"

[download]
url = "{MUSIC_URL}"
hash-format = "sha256"
hash = "{music_hash}"
'''
    meta_abs = os.path.join(CLIENT, MUSIC_META_REL.replace('/', os.sep))
    with open(meta_abs, 'w', encoding='utf-8', newline='\n') as f:
        f.write(meta_content)
    print(f"Wrote {MUSIC_META_REL} (sha256={music_hash[:12]}...)")

# 2. Build index.toml for everything in client/
skip_files = {
    'pack.toml',
    'index.toml',
    MUSIC_REL_PATH,
    'tacz/.export-state.json',
    'config/almostunified/debug.json',
}
skip_prefixes = (
    'saves/',
    'logs/',
    'crash-reports/',
    'screenshots/',
    'tacz/tacz_default_gun/',
)

entries = []
for root, _, files in os.walk(CLIENT):
    for fn in sorted(files):
        fp = os.path.join(root, fn)
        rel = os.path.relpath(fp, CLIENT).replace('\\', '/')
        if rel in skip_files or rel.startswith(skip_prefixes):
            continue
        if fn in ('options.txt', 'servers.dat', '.exodus-version', '.exodus-keep.txt', 'packwiz.json') or fn.endswith('.bak'):
            continue
        h = sha256_file(fp)
        is_meta = rel.endswith('.pw.toml')
        entries.append((rel, h, is_meta))

entries.sort(key=lambda x: x[0])

lines = ['hash-format = "sha256"', '']
for rel, h, is_meta in entries:
    lines.append('[[files]]')
    lines.append(f'file = "{toml_escape(rel)}"')
    lines.append(f'hash = "{h}"')
    if is_meta:
        lines.append('metafile = true')
    lines.append('')

index_path = os.path.join(CLIENT, 'index.toml')
with open(index_path, 'w', encoding='utf-8', newline='\n') as f:
    f.write('\n'.join(lines))

index_hash = sha256_file(index_path)

# 3. Build pack.toml
pack_content = f'''name = "StaTech Industry 2: Exodus"
author = "Arresok"
version = "1.2.0"
pack-format = "packwiz:1.1.0"

[index]
file = "index.toml"
hash-format = "sha256"
hash = "{index_hash}"

[versions]
minecraft = "1.21.1"
neoforge = "21.1.264"
'''
pack_path = os.path.join(CLIENT, 'pack.toml')
with open(pack_path, 'w', encoding='utf-8', newline='\n') as f:
    f.write(pack_content)

print(f"Generated client/index.toml ({len(entries)} files, sha256={index_hash[:12]}...)")
print(f"Generated client/pack.toml")
