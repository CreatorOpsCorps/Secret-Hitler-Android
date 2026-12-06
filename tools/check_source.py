#!/usr/bin/env python3
"""Narrow, fail-closed source configuration checks, not a full security audit."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
ns='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot()
app=manifest.find('application')
assert app is not None
assert app.get(ns+'allowBackup')=='false', 'Backup enabled'
assert app.get(ns+'usesCleartextTraffic')=='false', 'Cleartext not disabled'
assert not [e for e in manifest if e.tag.startswith('uses-permission')], 'Unexpected app permission'
components=[e for e in app if e.tag in ('activity','activity-alias','service','receiver','provider')]
assert len(components)==1 and components[0].tag=='activity', 'Unexpected manifest entry point'
assert components[0].get(ns+'name')=='.MainActivity' and components[0].get(ns+'exported')=='true'
assert components[0].find("intent-filter/action[@"+ns+"name='android.intent.action.MAIN']") is not None
activity=(root/'app/src/main/java/org/jmc/secrethitler/MainActivity.kt').read_text()
assert 'FLAG_SECURE' in activity, 'Missing screenshot protection configuration'
assert re.search(r'override fun onPause\(\).*?exposed\s*=\s*false',activity,re.S), 'Missing background privacy configuration'
workflow=(root/'.github/workflows/android-candidate.yml').read_text()
assert re.search(r'permissions:\s*\n\s*contents: read',workflow)
assert 'persist-credentials: false' in workflow
uses=re.findall(r'^\s*(?:-\s*)?uses:\s*([^\s#]+)',workflow,re.M)
assert uses and all(re.fullmatch(r'[\w./-]+@[0-9a-f]{40}',u) for u in uses), 'Unpinned CI action'
print(f'PASS: source manifest, launcher, no declared permissions, backup/cleartext flags, private-screen configuration, CI token scope, {len(uses)} pinned action references')
print('LIMIT: no merged manifest, APK, dynamic privacy, transitive dependency or vulnerability verification in this check')
