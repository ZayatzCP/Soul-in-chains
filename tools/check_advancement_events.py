#!/usr/bin/env python3
"""Every advancement that waits for an arcane_artifacts:event must wait for an event the code really fires,
or it can never be earned. Run from the repository root:  python3 tools/check_advancement_events.py"""
import json
import pathlib
import re
import sys

ADV = pathlib.Path('src/main/resources/data/arcane_artifacts/advancement')
JAVA = pathlib.Path('src/main/java')

code = '\n'.join(p.read_text(encoding='utf-8') for p in JAVA.rglob('*.java'))
fired = set(re.findall(r'"([a-z_]+)"', code))

missing = []
for path in sorted(ADV.rglob('*.json')):
    data = json.loads(path.read_text(encoding='utf-8'))
    for name, criterion in data.get('criteria', {}).items():
        if criterion.get('trigger') != 'arcane_artifacts:event':
            continue
        event = criterion.get('conditions', {}).get('event')
        if event not in fired:
            missing.append(f'{path.relative_to(ADV)} [{name}]: "{event}" is never fired in the code')

if missing:
    print('\n'.join(missing))
    sys.exit(1)
print('All advancement events are fired somewhere in the code.')
