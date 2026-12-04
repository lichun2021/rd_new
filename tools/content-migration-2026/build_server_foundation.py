"""Build current protocol, complete activity and server into an isolated Java8 candidate."""
import argparse
import datetime
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import zipfile

PROJECT_JARS = {'gamelib.jar', 'gameprotocol.jar', 'gameactivity.jar', 'gameserver.jar'}


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def dump(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')


def quote(value):
    return '"'+str(value).replace('\\', '/').replace('"', '\\"')+'"'


def snapshot(paths):
    return {str(p): sha(p) for p in paths}


def run(output, name, argv, inputs, arguments=None):
    phase=output/name; phase.mkdir(exist_ok=False)
    tmp=phase/'tmp'; tmp.mkdir()
    if arguments is not None:
        argfile=phase/'compile.args'
        argfile.write_text('\n'.join(map(quote, arguments))+'\n',encoding='utf-8')
        argv=list(argv)+['@'+str(argfile)]
        inputs=list(inputs)+[argfile]
    before=snapshot(inputs)
    env=os.environ.copy(); env.update(TMP=str(tmp),TEMP=str(tmp))
    start=datetime.datetime.now().astimezone().isoformat(); tick=time.perf_counter()
    with (phase/'output.log').open('wb') as log:
        proc=subprocess.run(list(map(str,argv)),cwd=phase,env=env,stdout=log,stderr=subprocess.STDOUT)
    after=snapshot(inputs)
    receipt=dict(argv=list(map(str,argv)),cwd=str(phase),started=start,
        finished=datetime.datetime.now().astimezone().isoformat(),seconds=time.perf_counter()-tick,
        exit=proc.returncode,log=str(phase/'output.log'),log_sha256=sha(phase/'output.log'),
        inputs_before=before,inputs_after=after,changed_inputs=[p for p in before if before[p]!=after[p]])
    dump(phase/'command.json',receipt)
    if proc.returncode or receipt['changed_inputs']:
        raise ValueError('Command failed or inputs changed: '+str(phase/'command.json'))
    return receipt


def jar_entries(path):
    with zipfile.ZipFile(path) as jar:
        names=jar.namelist()
        if len(names)!=len(set(names)):
            raise ValueError('Duplicate entries: '+str(path))
        for name in names:
            if name.startswith('/') or '\\' in name or '..' in name.split('/'):
                raise ValueError('Unsafe entry: '+name)
        return {n:hashlib.sha256(jar.read(n)).hexdigest() for n in names if not n.endswith('/')}


def package_payloads(payloads, output):
    """Write deterministic directory resources required by ordinary JAR scanners."""
    directories=set()
    for name,data in payloads.items():
        parts=name.split('/')
        if not name or name.endswith('/') or name.startswith('/') or '\\' in name or '\0' in name or ':' in parts[0] or any(p in ('','.','..') for p in parts):
            raise ValueError('Unsafe packaged file path: '+repr(name))
        if not isinstance(data,bytes):
            raise ValueError('Packaged payload must be bytes: '+name)
        directories.update('/'.join(parts[:i])+'/' for i in range(1,len(parts)))
    if any(name[:-1] in payloads for name in directories):
        raise ValueError('Packaged file conflicts with a parent directory')
    names=sorted(payloads, key=lambda n:(n!='META-INF/MANIFEST.MF',n))
    # JarInputStream recognizes a manifest only before ordinary package entries.
    ordered=([n for n in names if n=='META-INF/MANIFEST.MF']+sorted(directories)
             +[n for n in names if n!='META-INF/MANIFEST.MF'])
    with zipfile.ZipFile(output,'x',zipfile.ZIP_DEFLATED) as jar:
        for name in ordered:
            info=zipfile.ZipInfo(name,(1980,1,1,0,0,0))
            if name in directories:
                info.create_system=3;info.compress_type=zipfile.ZIP_STORED
                info.external_attr=(0o40755<<16)|0x10
                jar.writestr(info,b'')
            else:
                info.compress_type=zipfile.ZIP_DEFLATED
                jar.writestr(info,payloads[name])
    with zipfile.ZipFile(output) as jar:
        actual=jar.namelist()
        if len(actual)!=len(set(actual)) or set(actual)!=set(payloads)|directories:
            raise ValueError('Packaged directory/file membership mismatch')
        for info in jar.infolist():
            if info.filename in directories and (not info.is_dir() or jar.read(info)!=b'' or not info.external_attr&0x10 or (info.external_attr>>16)&0o170000!=0o040000):
                raise ValueError('Invalid packaged directory shape: '+info.filename)
        if jar.testzip() is not None:
            raise ValueError('Packaged CRC failure')
    return dict(path=str(output),sha256=sha(output),class_count=sum(n.endswith('.class') for n in payloads),
                entries=jar_entries(output),directories=sorted(directories),directory_count=len(directories))


def package(classes, resources, output, main=None):
    entries={p.relative_to(classes).as_posix():p for p in classes.rglob('*') if p.is_file()}
    if not entries or any(not n.endswith('.class') for n in entries):
        raise ValueError('Compiler output missing or contains non-class files')
    for n,p in entries.items():
        data=p.read_bytes()
        if data[:4]!=b'\xca\xfe\xba\xbe' or int.from_bytes(data[6:8],'big')!=52:
            raise ValueError('Not Java8 class: '+n)
    for name,path in resources:
        if name in entries or name.upper()=='META-INF/MANIFEST.MF':
            raise ValueError('Resource collision: '+name)
        entries[name]=path
    # JARs deliberately have no Class-Path; the explicit dependency manifest is authoritative.
    manifest='Manifest-Version: 1.0\r\n'+('Main-Class: '+main+'\r\n' if main else '')+'\r\n'
    payloads={n:p.read_bytes() for n,p in entries.items()}
    payloads['META-INF/MANIFEST.MF']=manifest.encode('ascii')
    return package_payloads(payloads,output)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for name in ('server-root','jdk','protocol-jdk','compat-result','output'):
        parser.add_argument('--'+name,type=Path,required=True)
    parser.add_argument('--dependency-manifest',type=Path,default=Path(__file__).with_name('server-foundation-dependencies.json'))
    parser.add_argument('--reuse-protocol-from',type=Path,help='Reuse an unchanged independently successful protocol phase from an earlier retained build')
    args=parser.parse_args()
    server,jdk,pjdk,compat,output,manifest=(p.resolve() for p in
        (args.server_root,args.jdk,args.protocol_jdk,args.compat_result,args.output,args.dependency_manifest))
    if output.exists() or output==server or server in output.parents:
        raise ValueError('Output must be a fresh directory outside the server tree')
    output.mkdir(parents=True,exist_ok=False)
    result=dict(schema='server-foundation-result-v1',success=False,exit=1,changed_inputs=[],
        scope='Complete isolated offline production build; no startup, services, database, deployment or gameplay acceptance')
    before={}; start=datetime.datetime.now().astimezone().isoformat(); tick=time.perf_counter()
    try:
        if not re.search(r'^JAVA_VERSION="1\.8\.',(jdk/'release').read_text(),re.M):
            raise ValueError('Business compiler/runtime must be actual JDK8')
        if not re.search(r'^JAVA_VERSION="17[.\"]',(pjdk/'release').read_text(),re.M):
            raise ValueError('Protocol compiler must be actual JDK17')
        accepted=json.loads(compat.read_text(encoding='utf-8-sig'))
        if not accepted.get('success') or accepted['exit'] or accepted['changed_inputs']:
            raise ValueError('Compatibility result is not successful/stable')
        gamelib=Path(accepted['candidate']).resolve()
        if sha(gamelib)!=accepted['candidate_sha256']:
            raise ValueError('Compatibility candidate hash differs')
        compat_inputs=json.loads((compat.parent/'inputs.json').read_text(encoding='utf-8-sig'))
        if any(not Path(p).is_file() or sha(p)!=h for p,h in compat_inputs['after'].items()):
            raise ValueError('Accepted compatibility inputs drifted')
        provenance_path=server/'compat/content-migration-2026/provenance.json'
        provenance=json.loads(provenance_path.read_text(encoding='utf-8-sig'))
        extra_compat_inputs=[]
        if 'recovered_activity_messages' in provenance:
            recovered=provenance['recovered_activity_messages']; recovered_path=Path(recovered['manifest']).resolve()
            if sha(recovered_path)!=recovered['sha256']:
                raise ValueError('Recovered activity-message manifest drifted')
            extra_compat_inputs.append(recovered_path)
        data=json.loads(manifest.read_text(encoding='utf-8-sig'))
        if data['schema']!='server-foundation-dependencies-v1':
            raise ValueError('Unknown dependency schema')
        dependencies=[]; dependency_entries={}; external_classes={}; duplicates={}
        for order,item in enumerate(data['dependencies']):
            p=Path(item['path']).resolve()
            if item['order']!=order or p in dependencies or not p.is_absolute() or p.suffix.lower()!='.jar':
                raise ValueError('Dependencies must be explicit ordered unique absolute JARs')
            if p.name.lower() in PROJECT_JARS or re.search(r'(^|/)(classes|online|test|tests|fixtures|build)(/|$)',p.as_posix(),re.I):
                raise ValueError('Forbidden project/test classpath: '+str(p))
            if sha(p)!=item['sha256']:
                raise ValueError('Dependency hash mismatch: '+str(p))
            entries=jar_entries(p); dependency_entries[str(p)]=entries
            with zipfile.ZipFile(p) as z:
                mf=z.read('META-INF/MANIFEST.MF').replace(b'\r\n ',b'') if 'META-INF/MANIFEST.MF' in entries else b''
                if re.search(br'(?im)^Class-Path:',mf):
                    raise ValueError('Implicit manifest Class-Path is forbidden: '+str(p))
            for name in entries:
                if name.endswith('.class') and not name.startswith('META-INF/'):
                    if name in external_classes:
                        duplicates.setdefault(name,[external_classes[name]]).append(str(p))
                    else: external_classes[name]=str(p)
            dependencies.append(p)
        tools=Path(data['aspectj_tools']['path']).resolve()
        if sha(tools)!=data['aspectj_tools']['sha256']:
            raise ValueError('AspectJ tools hash differs')
        with zipfile.ZipFile(tools) as z:
            if b'1.8.9' not in z.read('META-INF/MANIFEST.MF'):
                raise ValueError('Expected actual AspectJ1.8.9')
        protobuf=Path(data['protobuf_path']).resolve()
        if protobuf not in dependencies:
            raise ValueError('Explicit protobuf dependency missing')
        roots=dict(protocol=[server/'Code_Proto/1.4.109/Protobuf/Java/src/main/java'],
            activity=[server/'GameAcitivity/GameActivity/src/main/java'],
            server=[server/'src/main/java',server/'idipscript'])
        sources={k:sorted(p for root in rr for p in root.rglob('*.java')) for k,rr in roots.items()}
        aspects={k:sorted(p for root in rr for p in root.rglob('*.aj')) for k,rr in roots.items()}
        if any(not rr.is_dir() for r in roots.values() for rr in r) or any(not v for v in sources.values()):
            raise ValueError('Missing production source root')
        expected_aspects={'activity':[server/'GameAcitivity/GameActivity/src/main/java/com/hawk/activity/aop/DBEntityAspect.aj'],
            'server':sorted([server/'src/main/java/com/hawk/game/aop/DBEntityAspect.aj',server/'src/main/java/com/hawk/game/module/obelisk/service/mission/data/ObeliskAspect.aj'])}
        if aspects['protocol'] or any(aspects[k]!=v for k,v in expected_aspects.items()):
            raise ValueError('Unexpected production aspect inventory')
        resources={}
        for key,root in [('protocol',server/'Code_Proto/1.4.109/Protobuf/Java/src/main/resources'),
                         ('activity',server/'GameAcitivity/GameActivity/src/main/resources'),
                         ('server',server/'src/main/resources')]:
            resources[key]=[(p.relative_to(root).as_posix(),p) for p in sorted(root.rglob('*')) if p.is_file()]
        if [n for n,p in resources['server']]!=['svn_info.txt'] or resources['activity'] or resources['protocol']:
            raise ValueError('Unexpected resource inventory requires explicit scope review')
        inputs=[Path(__file__).resolve(),Path(__file__).with_name('README-server-foundation.md'),manifest,compat,gamelib,compat.parent/'inputs.json',tools,jdk/'release',pjdk/'release',
            jdk/'bin/java.exe',jdk/'bin/javac.exe',jdk/'jre/lib/rt.jar',pjdk/'bin/javac.exe',
            server/'build.gradle',server/'GameAcitivity/GameActivity/build.gradle']+dependencies
        inputs += list(map(Path,compat_inputs['after']))+extra_compat_inputs
        inputs += [p for group in (sources,aspects) for vv in group.values() for p in vv]
        inputs += [p for vv in resources.values() for n,p in vv]
        before=snapshot(inputs)
        dump(output/'inputs.json',dict(before=before))
        inventory={k:dict(java=[str(p) for p in sources[k]],aspects=[str(p) for p in aspects[k]],resources=[dict(name=n,path=str(p)) for n,p in resources[k]]) for k in roots}
        result.update(source_counts={k:len(v) for k,v in sources.items()},aspect_counts={k:len(v) for k,v in aspects.items()})
        dump(output/'sources.json',inventory)
        dump(output/'dependencies.json',dict(manifest=str(manifest),sha256=sha(manifest),dependencies=data['dependencies'],
            aspectj_tools=data['aspectj_tools'],external_duplicate_classes=duplicates,
            policy='First explicit dependency wins for preexisting third-party overlaps; no project artifact can come from dependencies.'))
        dump(output/'dependency-entries.json',dependency_entries)
        lib=output/'candidate/lib'; lib.mkdir(parents=True)
        shutil.copyfile(gamelib,lib/'gamelib.jar')
        artifacts={'gamelib':dict(path=str(lib/'gamelib.jar'),sha256=sha(lib/'gamelib.jar'),entries=jar_entries(lib/'gamelib.jar'))}
        commands=[]
        for key in ('protocol','activity','server'):
            if key=='protocol' and args.reuse_protocol_from:
                prior=args.reuse_protocol_from.resolve()
                prior_inputs=json.loads((prior/'inputs.json').read_text(encoding='utf-8-sig'))
                prior_sources=json.loads((prior/'sources.json').read_text(encoding='utf-8-sig'))
                receipt=json.loads((prior/'protocol-compile/command.json').read_text(encoding='utf-8-sig'))
                art=json.loads((prior/'artifacts-partial.json').read_text(encoding='utf-8-sig'))['gameprotocol']
                protocol_inputs=sources['protocol']+[protobuf,pjdk/'bin/javac.exe',pjdk/'release']
                if receipt['exit'] or receipt['changed_inputs'] or prior_sources['protocol']!=inventory['protocol']:
                    raise ValueError('Reusable protocol phase was not successful or inventory differs')
                for p in protocol_inputs:
                    if prior_inputs['before'].get(str(p))!=sha(p):
                        raise ValueError('Reusable protocol input differs: '+str(p))
                logfile=Path(receipt['log']); argfile=prior/'protocol-compile/compile.args'
                if sha(logfile)!=receipt['log_sha256'] or sha(argfile)!=receipt['inputs_after'][str(argfile)]:
                    raise ValueError('Reusable protocol command evidence differs')
                old_args=argfile.read_text(encoding='utf-8')
                expected_cp=quote(str(protobuf))
                if old_args.splitlines()[:2]!=['"--release"','"8"'] or old_args.splitlines()[old_args.splitlines().index('"-classpath"')+1]!=expected_cp:
                    raise ValueError('Reusable protocol compiler boundary differs')
                source_jar=Path(art['path'])
                if sha(source_jar)!=art['sha256'] or jar_entries(source_jar)!=art['entries']:
                    raise ValueError('Reusable protocol artifact differs')
                with zipfile.ZipFile(source_jar) as z:
                    for name in z.namelist():
                        if name.endswith('.class'):
                            binary=z.read(name)
                            if binary[:4]!=b'\xca\xfe\xba\xbe' or int.from_bytes(binary[6:8],'big')!=52:
                                raise ValueError('Reusable protocol not Java8')
                with zipfile.ZipFile(source_jar) as z:
                    payloads={n:z.read(n) for n in z.namelist() if not n.endswith('/')}
                artifacts['gameprotocol']=package_payloads(payloads,lib/'gameprotocol.jar')
                if artifacts['gameprotocol']['entries']!=art['entries']:
                    raise ValueError('Reusable protocol file payloads changed during directory normalization')
                binding=dict(source_build=str(prior),source_artifact=art,source_command=receipt,
                    protocol_inputs=snapshot(protocol_inputs),normalized_artifact=artifacts['gameprotocol'],
                    policy='Only successful immutable unchanged protocol file payloads reused; deterministic parent directory resources regenerated; failed activity outputs never reused')
                dump(output/'protocol-reuse.json',binding)
                reuse_inputs=[prior/'inputs.json',prior/'sources.json',prior/'protocol-compile/command.json',argfile,logfile,prior/'artifacts-partial.json',source_jar]
                inputs += reuse_inputs
                before.update(snapshot(reuse_inputs))
                dump(output/'artifacts-partial.json',artifacts)
                continue
            raw=output/(key+'-raw'); raw.mkdir()
            empty=output/(key+'-empty-sourcepath'); empty.mkdir()
            cp=[protobuf] if key=='protocol' else [lib/'gamelib.jar',lib/'gameprotocol.jar']+([lib/'gameactivity.jar'] if key=='server' else [])+dependencies
            options=['-encoding','UTF-8','-proc:none','-implicit:none','-sourcepath',empty,'-classpath',os.pathsep.join(map(str,cp)),'-d',raw]
            if key=='protocol':
                compiler=pjdk/'bin/javac.exe'; options=['--release','8']+options
            else:
                compiler=jdk/'bin/javac.exe'; options=['-source','1.8','-target','1.8','-bootclasspath',jdk/'jre/lib/rt.jar','-Xmaxerrs','2000','-Xmaxwarns','100']+options
            commands.append(run(output,key+'-compile',[compiler,'-J-Xmx4g'],inputs+cp,options+sources[key]))
            final=raw
            if aspects[key]:
                final=output/(key+'-woven'); final.mkdir()
                # AspectJ1.8.9 does not implement javac's -sourcepath option. Its only
                # production sources are the explicit aspects; all Java inputs are
                # the completed raw inpath, and the source roots are explicitly empty.
                ajc=['-1.8','-encoding','UTF-8','-proc:none','-sourceroots',empty,'-classpath',os.pathsep.join(map(str,cp)),
                    '-inpath',raw,'-d',final,'-showWeaveInfo']+aspects[key]
                commands.append(run(output,key+'-weave',[jdk/'bin/java.exe','-Xmx4g','-cp',tools,'org.aspectj.tools.ajc.Main']+ajc,inputs+cp+list(raw.rglob('*.class'))))
                raw_names={p.relative_to(raw) for p in raw.rglob('*.class')}
                final_names={p.relative_to(final) for p in final.rglob('*.class')}
                expected_aspect_names={p.relative_to(next(r for r in roots[key] if r in p.parents)).with_suffix('.class') for p in aspects[key]}
                if final_names!=raw_names|expected_aspect_names:
                    raise ValueError('Weave lost Java outputs or generated unexpected/implicit source classes')
            name={'protocol':'gameprotocol','activity':'gameactivity','server':'gameserver'}[key]
            artifacts[name]=package(final,resources[key],lib/(name+'.jar'),'com.hawk.game.GsMain' if key=='server' else None)
            dump(output/'artifacts-partial.json',artifacts)
        seen={}
        for name,art in artifacts.items():
            for entry in art['entries']:
                if entry.endswith('.class'):
                    if entry in seen: raise ValueError('Duplicate production class: '+entry)
                    if entry in external_classes: raise ValueError('Project class shadows external dependency: '+entry)
                    seen[entry]=name
        dump(output/'artifacts.json',artifacts)
        dump(output/'commands.json',commands)
        result.update(success=True,exit=0,artifacts=artifacts,source_counts={k:len(v) for k,v in sources.items()},
            aspect_counts={k:len(v) for k,v in aspects.items()},dependency_manifest=str(output/'dependencies.json'),
            source_manifest=str(output/'sources.json'),input_manifest=str(output/'inputs.json'),artifact_manifest=str(output/'artifacts.json'),
            compat_result=str(compat),compat_result_sha256=sha(compat),authored_mapping_sha256=accepted['authored_mapping_sha256'])
    except Exception as exc:
        result['error']=str(exc)
    finally:
        after={p:sha(p) if Path(p).is_file() else None for p in before}
        result['changed_inputs']=[p for p in before if before[p]!=after[p]]
        if result['changed_inputs']: result.update(success=False,exit=1,error='Input drift detected')
        dump(output/'inputs.json',dict(before=before,after=after,changed_inputs=result['changed_inputs']))
        result.update(started=start,finished=datetime.datetime.now().astimezone().isoformat(),seconds=time.perf_counter()-tick)
        dump(output/'result.json',result)
    print(json.dumps({k:result.get(k) for k in ('success','exit','error','seconds','source_counts','aspect_counts')},ensure_ascii=False))
    return result['exit']


if __name__=='__main__':
    sys.exit(main())
