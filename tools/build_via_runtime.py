"""Assemble the pinned, already JVM-downgraded Via runtime (Java 8).

Usage: python tools/build_via_runtime.py [--cache ~/.gradle/caches] [--input-dir DIR]
Input-dir may contain the eleven filenames below, allowing an offline rebuild.
No Minecraft, Netty, ASM, Guava, Gson, or other host classes are copied.
"""
from pathlib import Path
import argparse,hashlib,json,struct,zipfile,shutil,subprocess,tempfile
NAMES=[
'viaversion-common-5.12.3-downgraded-1.8.jar',
'viabackwards-common-5.12.3-downgraded-1.8.jar',
'viarewind-common-4.2.0-downgraded-1.8.jar',
'ViaLegacy-3.1.0-downgraded-1.8.jar',
'viaaprilfools-common-4.2.4-downgraded-1.8.jar',
'mc_biome-1.171.1-downgraded-1.8.jar',
'mc_noise-1.171.1-downgraded-1.8.jar',
'mc_seed-1.171.2-downgraded-1.8.jar',
'mc_math-1.171.0-downgraded-1.8.jar',
'mc_core-1.210.0-downgraded-1.8.jar',
'jvmdowngrader-java-api-2.0.1-downgraded-8.jar']
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--cache',type=Path,default=Path.home()/'.gradle/caches')
    parser.add_argument('--input-dir',type=Path)
    parser.add_argument('--javac',help='Java 8+ compiler for the checked-in Java 8 codec override')
    parser.add_argument('--output',type=Path,default=Path(__file__).resolve().parents[1]/'libs/via-protocol-java8-26.3.jar')
    args=parser.parse_args()
    jars=[]
    for name in NAMES:
        if args.input_dir:matches=list(args.input_dir.rglob(name))
        elif name.startswith('jvmdowngrader'):
            matches=list((args.cache/'modules-2/files-2.1/xyz.wagyourtail.jvmdowngrader/jvmdowngrader-java-api/2.0.1').rglob(name))
        else:matches=list((args.cache/'8.8/transforms').glob('*/transformed/'+name))
        if len(matches)!=1:raise SystemExit(f'Expected exactly one {name}; got {len(matches)}. Supply --input-dir with pinned downgraded inputs.')
        jars.append(matches[0])
    entries={};services={};origins=[];class_count=0
    for jar in jars:
        origins.append({'file':jar.name,'sha256':hashlib.sha256(jar.read_bytes()).hexdigest()})
        with zipfile.ZipFile(jar) as source:
            for entry in source.infolist():
                name=entry.filename
                upper=name.upper()
                if entry.is_dir() or upper=='META-INF/MANIFEST.MF' or upper.endswith(('.SF','.RSA','.DSA')) or name.startswith('META-INF/versions/') or name.endswith('/module-info.class') or name=='module-info.class':continue
                data=source.read(entry)
                if name.startswith('META-INF/services/'):
                    lines=services.setdefault(name,set());lines.update(x.strip() for x in data.decode('utf-8').splitlines() if x.strip() and not x.startswith('#'));continue
                if name.endswith('.class'):
                    major=struct.unpack('>H',data[6:8])[0]
                    if major>52:raise SystemExit(f'{jar.name}!{name}: class version {major}, not Java 8')
                    class_count+=1
                if name in entries and entries[name]!=data:
                    # Preserve each upstream notice under its owning library rather than losing it.
                    if 'license' in name.lower() or 'notice' in name.lower() or upper.startswith('META-INF/'):
                        entries[f'META-INF/licenses/{jar.stem}/{name}']=data;continue
                    raise SystemExit(f'Conflicting runtime entry: {name}')
                entries[name]=data
    for name,lines in services.items():entries[name]=('\n'.join(sorted(lines))+'\n').encode()
    entries.pop('META-INF/services/javax.annotation.processing.Processor',None)
    # The upstream bulk long-array codec uses MethodHandles.byteBufferViewVarHandle,
    # which cannot be emulated by the generic JVM downgrader. Compile the native
    # Java 8 implementation from the project into the runtime as well as the mod.
    project=Path(__file__).resolve().parents[1]
    override=project/'src/main/java/com/viaversion/viaversion/api/type/types/LongArrayType.java'
    javac=args.javac or shutil.which('javac')
    if not javac:raise SystemExit('Supply --javac with a Java 8+ compiler for the codec override')
    supporting=[]
    for relative in ['io.netty/netty-all/4.0.23.Final','com.google.guava/guava/17.0']:
        candidates=list((args.cache/'modules-2/files-2.1'/relative).glob('*/*.jar'))
        if len(candidates)!=1:raise SystemExit('Missing build-only override dependency '+relative)
        supporting.append(candidates[0])
    with tempfile.TemporaryDirectory(prefix='neoraven-via-runtime-') as folder:
        scratch=Path(folder);base=scratch/'runtime.jar';classes=scratch/'classes';classes.mkdir()
        with zipfile.ZipFile(base,'w') as library:
            for name,data in entries.items():library.writestr(name,data)
        import os
        command=[javac,'-proc:none','-encoding','UTF-8','-source','8','-target','8','-Xlint:-options',
                 '-cp',os.pathsep.join(str(p) for p in [base,*supporting]),'-d',str(classes),str(override)]
        subprocess.run(command,check=True,capture_output=True,text=True)
        output_class=classes/'com/viaversion/viaversion/api/type/types/LongArrayType.class'
        entries['com/viaversion/viaversion/api/type/types/LongArrayType.class']=output_class.read_bytes()
    metadata={'purpose':'NeoRaven standalone Java 8 Via runtime, Minecraft 26.3','libraries':origins,'maximum_class_version':52,'merged_service_files':len(services),
              'source_overrides':[{'file':str(override.relative_to(project)).replace('\\','/'),'sha256':hashlib.sha256(override.read_bytes()).hexdigest()}]}
    entries['META-INF/neoraven-via-runtime.json']=(json.dumps(metadata,indent=2)+'\n').encode()
    entries['META-INF/MANIFEST.MF']=b'Manifest-Version: 1.0\r\nImplementation-Title: NeoRaven Via Java 8 Runtime\r\nImplementation-Version: 5.12.3-26.3\r\n\r\n'
    args.output.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(args.output,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=9) as output:
        for name,data in sorted(entries.items()):
            info=zipfile.ZipInfo(name,(2026,12,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;output.writestr(info,data)
    metadata.update({'runtime_sha256':hashlib.sha256(args.output.read_bytes()).hexdigest(),'runtime_entries':len(entries),'input_classes':class_count})
    args.output.with_suffix('.json').write_text(json.dumps(metadata,indent=2)+'\n',encoding='utf-8')
    print(json.dumps({'output':str(args.output),'bytes':args.output.stat().st_size,**metadata},indent=2))
if __name__=='__main__':main()
