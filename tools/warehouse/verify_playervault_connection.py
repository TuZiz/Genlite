"""Run the real Genlite/PlayerVault state writers together, without a Minecraft server.

Build/test both projects first. Uses the exact PlayerVault test dependency classpath.
Item payloads are synthetic fixtures; this does not verify Bukkit/CE or live DSB.
"""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET


def main():
    parser = argparse.ArgumentParser()
    genlite = Path(__file__).resolve().parents[2]
    parser.add_argument('--playervault', type=Path, default=genlite.parent / 'PlayerVault')
    args = parser.parse_args()
    report = args.playervault / 'target/surefire-reports/TEST-cn.playervault.storage.LegacyImportTest.xml'
    properties = ET.parse(report).iter('property')
    classpath = next(p.attrib['value'] for p in properties if p.attrib['name'] == 'java.class.path')
    classpath += os.pathsep + str(genlite / 'target/classes')
    verification = genlite / 'target/verification/warehouse-connection'
    verification.mkdir(parents=True, exist_ok=True)
    compiled = verification / 'classes'
    compiled.mkdir(exist_ok=True)
    source = Path(__file__).with_name('VerifyPlayerVaultConnection.java')
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', classpath, '-d', str(compiled), str(source)], check=True)
    run_directory = Path(tempfile.mkdtemp(prefix='probe-', dir=verification))
    result = subprocess.run(['java', '-cp', str(compiled) + os.pathsep + classpath,
                             'VerifyPlayerVaultConnection', str(run_directory),
                             str(genlite / 'src/main/resources/genlite')], capture_output=True, text=True)
    log = result.stdout + result.stderr
    (run_directory / 'probe.log').write_text(log, encoding='utf-8')
    print(log, end='')
    print('Evidence:', run_directory)
    if result.returncode:
        raise SystemExit(result.returncode)


if __name__ == '__main__':
    main()
