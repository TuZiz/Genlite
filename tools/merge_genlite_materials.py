"""Merge the old CE material pack without changing IDs or overwriting custom files.

Usage: python tools/merge_genlite_materials.py <resources-root> <backup-directory>
The old folder is archived outside the resources root after a verified copy.
"""
from pathlib import Path
import hashlib
import shutil
import sys


def digest(path):
    return hashlib.sha256(path.read_bytes()).digest()


def merge(root, backup):
    root, backup = root.resolve(strict=True), backup.resolve()
    source, destination = root / 'genlite-materials', root / 'genlite'
    if not source.exists():
        print(f'Already merged: {root}')
        return
    if backup == root or backup.is_relative_to(root):
        raise ValueError('Backup must be outside the resources root')
    if backup.exists():
        raise ValueError(f'Backup directory already exists: {backup}')
    if not destination.is_dir() or source.is_symlink() or destination.is_symlink():
        raise ValueError('Expected real genlite and genlite-materials directories')
    renames = {'configuration/categories.yml': 'configuration/material-categories.yml',
               'configuration/materials.yml': 'configuration/material-items.yml'}
    copies = []
    for path in source.rglob('*'):
        if path.is_symlink():
            raise ValueError(f'Symlink not supported: {path}')
        if not path.is_file() or path.relative_to(source).as_posix() == 'pack.yml':
            continue
        relative = path.relative_to(source).as_posix()
        target = destination / renames.get(relative, relative)
        if target.exists() and (not target.is_file() or digest(path) != digest(target)):
            raise ValueError(f'Conflicting file; nothing changed: {target}')
        copies.append((path, target))
    backup.mkdir(parents=True)
    shutil.copytree(destination, backup / 'genlite-before')
    shutil.copytree(source, backup / 'genlite-materials-before')
    for path, target in copies:
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, target)
        if digest(path) != digest(target):
            raise IOError(f'Copy verification failed: {target}; original retained')
    # Fixed child path; the backup is explicitly outside the active resource root.
    shutil.move(str(source), str(backup / 'genlite-materials-archived'))
    print(f'Merged {len(copies)} files into {destination}; backup: {backup}')


if __name__ == '__main__':
    merge(Path(sys.argv[1]), Path(sys.argv[2]))
