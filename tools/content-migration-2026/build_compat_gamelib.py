"""Build the four recovered gamelib families into a new, isolated JDK8 candidate."""
import argparse
import copy
import datetime
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import zipfile

V1_SHA256 = '00eb74cc40248584419aa3c67ce45c6c51553777b06f38af2c91030074a0b7ae'
FAMILIES = ('com/hawk/log/Action', 'com/hawk/log/LogConst',
            'com/hawk/util/TimeUtil', 'com/hawk/gamelib/GameConst')
NEW_CLASSES = {'com/hawk/log/LogConst$PushEventType.class',
               'com/hawk/log/LogConst$PlatHarmonyParam.class'}


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def dump(path, value):
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def target(name):
    return any(name == f + '.class' or (name.startswith(f + '$') and name.endswith('.class'))
               for f in FAMILIES)


def checked_entries(jar):
    entries = jar.infolist()
    names = [i.filename for i in entries]
    if len(set(names)) != len(names):
        raise ValueError('Duplicate JAR entries')
    for name in names:
        if '\\' in name or name.startswith('/') or '..' in name.split('/'):
            raise ValueError('Unsafe JAR entry: ' + name)
        if re.search(r'(^|/)(test|tests|fixtures)(/|$)|(?:Test|Fixture)\.class$', name, re.I):
            raise ValueError('Test/fixture entry: ' + name)
    return entries


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--server-root', type=Path, required=True)
    parser.add_argument('--jdk', type=Path, required=True)
    parser.add_argument('--dependency-manifest', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--original-library', type=Path,
                        help='Original provenance-matched gamelib before the runtime overlay')
    args = parser.parse_args()
    server, jdk, output = (p.resolve() for p in (args.server_root, args.jdk, args.output))
    if output == server or server in output.parents or output.exists():
        raise ValueError('Output must be a fresh isolated directory outside the server tree')
    output.mkdir(parents=True, exist_ok=False)
    result = {'exit': 1, 'success': False, 'changed_inputs': [], 'scope': 'Isolated compatibility library; no deployment or full-server acceptance'}
    before = {}
    started = datetime.datetime.now().astimezone().isoformat()
    tick = time.perf_counter()
    try:
        root = server / 'compat/content-migration-2026'
        original = (args.original_library or server / 'lib/gamelib.jar').resolve()
        mapping = root / 'authored-library-v1.json'
        provenance = root / 'provenance.json'
        manifest = args.dependency_manifest.resolve()
        sources = [root / 'src/main/java' / (f + '.java') for f in FAMILIES]
        if set((root / 'src/main/java').rglob('*.*')) != set(sources):
            raise ValueError('Unexpected production source files')
        if sha(mapping) != V1_SHA256:
            raise ValueError('Immutable authored v1 mapping differs; existing assignments cannot be reordered')
        prov = json.loads(provenance.read_text(encoding='utf-8-sig'))
        if sha(original) != prov['original_library']['sha256']:
            raise ValueError('Original gamelib differs from recovered provenance')
        data = json.loads(manifest.read_text(encoding='utf-8-sig'))
        if data.get('schema') != 'compat-gamelib-dependencies-v1':
            raise ValueError('Unknown dependency schema')
        dependencies = []
        seen_classes = set()
        for dep in data['dependencies']:
            path = Path(dep['path']).resolve()
            if not Path(dep['path']).is_absolute() or path.suffix.lower() != '.jar' or path in dependencies:
                raise ValueError('Dependency must be a unique explicit absolute JAR')
            if re.search(r'(^|/)(build|online|classes|test|tests|fixtures)(/|$)', path.as_posix(), re.I) or path.name.lower() in {'gamelib.jar', 'gameserver.jar', 'gameactivity.jar', 'gameprotocol.jar'}:
                raise ValueError('Forbidden project/candidate/test classpath: ' + str(path))
            if sha(path) != dep['sha256']:
                raise ValueError('Dependency hash mismatch: ' + str(path))
            with zipfile.ZipFile(path) as jar:
                classes = {n for n in jar.namelist() if n.endswith('.class') and not n.startswith('META-INF/')}
                if seen_classes & classes or any(target(n) for n in classes):
                    raise ValueError('Duplicate/target classes in dependencies')
                seen_classes.update(classes)
            dependencies.append(path)
        if not {'org/hawk/os/HawkTime.class', 'org/hawk/log/HawkLog.class'}.issubset(seen_classes):
            raise ValueError('Explicit original Hawk dependency missing')
        javac = jdk / 'bin/javac.exe'
        if not re.search(r'^JAVA_VERSION="1\.8\.', (jdk/'release').read_text(encoding='utf-8'), re.M):
            raise ValueError('An actual JDK8 installation is required')
        inputs = [Path(__file__).resolve(), original, mapping, provenance, manifest, root/'README.md', javac,
                  jdk/'bin/java.exe', jdk/'jre/lib/rt.jar', jdk/'release'] + sources + dependencies
        before = {str(p): sha(p) for p in inputs}
        dump(output/'inputs.json', {'before': before})
        with zipfile.ZipFile(original) as base:
            entries = checked_entries(base)
            signatures = [i.filename for i in entries if re.match(r'META-INF/[^/]+\.(SF|RSA|DSA|EC)$', i.filename, re.I)]
            mf = base.read('META-INF/MANIFEST.MF') if 'META-INF/MANIFEST.MF' in base.namelist() else b''
            if signatures or re.search(br'(?im)^[-A-Za-z0-9]*Digest(?:-Manifest)?:', mf):
                raise ValueError('Signed input cannot retain valid signatures after family replacement')
            old_targets = {i.filename for i in entries if target(i.filename)}
            classes = output/'classes'; classes.mkdir()
            empty_source = output/'empty-sourcepath'; empty_source.mkdir()
            temp = output/'tmp'; temp.mkdir()
            argv = [str(javac), '-encoding', 'UTF-8', '-source', '1.8', '-target', '1.8', '-proc:none',
                    '-sourcepath', str(empty_source), '-cp', os.pathsep.join(map(str, dependencies)),
                    '-d', str(classes)] + list(map(str, sources))
            env = os.environ.copy(); env.update(TMP=str(temp), TEMP=str(temp))
            compile_start = datetime.datetime.now().astimezone().isoformat(); compile_tick = time.perf_counter()
            proc = subprocess.run(argv, cwd=output, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
            log = output/'compile.log'; log.write_bytes(proc.stdout)
            command = {'argv':argv,'cwd':str(output),'started':compile_start,'finished':datetime.datetime.now().astimezone().isoformat(),
                       'seconds':time.perf_counter()-compile_tick,'exit':proc.returncode,'log':str(log),'log_sha256':sha(log)}
            dump(output/'compile-command.json',command)
            result.update(compiler_exit=proc.returncode, compile=command)
            if proc.returncode:
                raise ValueError('Compatibility compilation failed; see complete compile.log')
            generated = {p.relative_to(classes).as_posix():p for p in classes.rglob('*') if p.is_file()}
            if set(generated) != old_targets | NEW_CLASSES:
                raise ValueError('Unknown/missing generated entries: ' + repr(sorted(set(generated) ^ (old_targets | NEW_CLASSES))))
            for path in generated.values():
                value=path.read_bytes()
                if value[:4] != b'\xca\xfe\xba\xbe' or int.from_bytes(value[6:8],'big') != 52:
                    raise ValueError('Not Java8 bytecode: ' + str(path))
            candidate = output/'gamelib.jar'
            with zipfile.ZipFile(candidate, 'x') as jar:
                for info in entries:
                    if info.filename not in old_targets:
                        jar.writestr(copy.copy(info), base.read(info))
                for name,path in sorted(generated.items()):
                    info=zipfile.ZipInfo(name,(1980,1,1,0,0,0)); info.compress_type=zipfile.ZIP_DEFLATED
                    jar.writestr(info,path.read_bytes())
            records=[]
            with zipfile.ZipFile(candidate) as jar:
                checked_entries(jar)
                if set(jar.namelist()) != set(base.namelist()) | NEW_CLASSES:
                    raise ValueError('Candidate entry set mismatch')
                for info in entries:
                    name=info.filename
                    if name not in old_targets and jar.read(name) != base.read(info):
                        raise ValueError('Non-target bytes changed: '+name)
                for name in jar.namelist():
                    records.append({'name':name,'sha256':hashlib.sha256(jar.read(name)).hexdigest(),
                                    'operation':'replaced' if name in old_targets else 'added' if name in NEW_CLASSES else 'preserved'})
            dump(output/'entries.json',{'entries':records,'signature_entries':signatures,'signed_manifest':False,
                                       'policy':'Unsigned input; no signatures removed or invalid signatures retained.'})
            result.update(exit=0,success=True,candidate=str(candidate),candidate_sha256=sha(candidate),
                          original_library=str(original),original_library_sha256=before[str(original)],
                          authored_mapping_sha256=before[str(mapping)],replaced_entries=sorted(old_targets),
                          added_entries=sorted(NEW_CLASSES),preserved_entries=[i.filename for i in entries if i.filename not in old_targets])
    except Exception as exc:
        result['error'] = str(exc)
    finally:
        after={p:sha(p) if Path(p).exists() else None for p in before}
        result['changed_inputs']=[p for p in before if before[p]!=after[p]]
        if result['changed_inputs']:
            result.update(exit=1,success=False,error='Input drift detected')
        dump(output/'inputs.json',{'before':before,'after':after,'changed_inputs':result['changed_inputs']})
        result.update(started=started,finished=datetime.datetime.now().astimezone().isoformat(),seconds=time.perf_counter()-tick)
        dump(output/'result.json',result)
    print(json.dumps({'exit':result['exit'],'success':result['success'],'error':result.get('error'),'output':str(output)}))
    return result['exit']


if __name__ == '__main__':
    sys.exit(main())
