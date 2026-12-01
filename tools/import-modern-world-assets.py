"""Import namespaced Unfair block visuals and actual vanilla 26.3 baked entity geometry.

Requires local owned game archives, an actual vanilla Block List report, and geometry
exported by ExportModernModels against that same game build. No game registry is changed.
"""
import argparse,copy,hashlib,json,pathlib,re,zipfile
try:
    from legacy_block_atlas import native_entity_models
except ModuleNotFoundError as error:
    if error.name != 'legacy_block_atlas':
        raise
    from tools.legacy_block_atlas import native_entity_models

def write(path,data):
 path.parent.mkdir(parents=True,exist_ok=True)
 path.write_bytes(data if isinstance(data,bytes) else json.dumps(data,ensure_ascii=False,separators=(',',':')).encode('utf8'))
def modern_blockstate_name(name,definition):
 # The legacy archive calls the full cube snow and the layered block snow_layer.
 # The modern registry calls them snow_block and snow; already-modern inputs
 # retain their snow name when their variants include the layers property.
 if name=='snow_layer':return 'snow'
 if name=='snow' and not any('layers=' in key for key in definition.get('variants',{})):return 'snow_block'
 return name

def main():
 p=argparse.ArgumentParser();p.add_argument('--unfair',required=True);p.add_argument('--vanilla',required=True);p.add_argument('--blocks',required=True);p.add_argument('--entities',required=True);p.add_argument('--output',required=True);a=p.parse_args()
 out=pathlib.Path(a.output);u=zipfile.ZipFile(a.unfair);v=zipfile.ZipFile(a.vanilla);un=set(u.namelist());vn=set(v.namelist());textures=set();models={};missing=[]
 def clean(s):
  s=s.removeprefix('minecraft:')
  if not re.fullmatch(r'[a-z0-9_./-]+',s) or '..' in s.split('/'):raise ValueError(s)
  return s
 def modelref(s):
  s=clean(s)
  if s.startswith('builtin/'):return s
  # ModelBlockDefinition's 1.8 deserializer prepends block/ to every
  # blockstate model location. Store the reference without that prefix.
  if s.startswith('block/'):s=s[6:]
  return 'boop:modern/'+s
 def textureref(s):
  if s.startswith('#'):return s
  s=clean(s);textures.add(s);return 'boop:modern/'+s
 sources={pathlib.PurePosixPath(name).relative_to('assets/minecraft/models').as_posix()[:-5]:json.loads(u.read(name)) for name in un if name.startswith('assets/minecraft/models/block/') and name.endswith('.json')}
 flattened={}
 def flatten(name,parents=()):
  if name in flattened:return copy.deepcopy(flattened[name])
  if name in parents:raise ValueError('Cyclic model parent: '+name)
  data=copy.deepcopy(sources[name]);parent=clean(data.pop('parent','')) if data.get('parent') else None
  base={}
  if parent and not parent.startswith('builtin/'):
   if not parent.startswith('block/'):parent='block/'+parent
   if parent not in sources:raise ValueError('Missing model parent: '+parent)
   base=flatten(parent,parents+(name,))
  textures={**base.get('textures',{}),**data.get('textures',{})}
  def resolve_tex(value,seen=()):
   if not value.startswith('#'):return value
   key=value[1:]
   if key in seen:return value
   return resolve_tex(textures.get(key,value),seen+(key,))
  textures={k:resolve_tex(v) for k,v in textures.items()}
  display={**base.get('display',{}),**data.get('display',{})}
  base.update(data);base['textures']=textures
  if display:base['display']=display
  # 1.8 forbids parent+elements and cannot parse display-only abstract models.
  # Bake inherited geometry into standalone models; true entity/empty models
  # use the native built-in renderer marker so the world keeps its fallback.
  if not base.get('elements'):base['parent']='builtin/entity';base.pop('elements',None)
  else:base.pop('parent',None)
  flattened[name]=copy.deepcopy(base);return base
 for name in sorted(sources):
  data=flatten(name)
  data['textures']={k:textureref(s) for k,s in data.get('textures',{}).items()}
  for element in data.get('elements',[]):
   for face in element.get('faces',{}).values():
    if isinstance(face.get('texture'),str) and not face['texture'].startswith('#'):
     raw=face['texture'];key=raw if raw in data.get('textures',{}) else next((k for k,v in data.get('textures',{}).items() if v.endswith('/'+raw)),None)
     face['texture']='#'+key if key else textureref(raw)
  models[name]=data;write(out/('assets/boop/models/modern/'+name+'.json'),data)
  # 1.8's blockstate Variant deserializer always prepends "block/" to model
  # references. Keep full parent locations intact and bridge that native lookup.
  bridge=name[6:] if name.startswith('block/') else name
  # Canonical 1.8 ModelResourceLocation adds block/ to boop:modern/name;
  # duplicate the flattened model at that exact resource path instead of
  # relying on a parent lookup during the bake event.
  write(out/('assets/boop/models/block/modern/'+bridge+'.json'),data)
 states={}
 def applications(x):
  if isinstance(x,list):return [applications(y) for y in x]
  y=copy.deepcopy(x)
  if 'model'in y:y['model']=modelref(y['model'])
  return y
 for name in sorted(un):
  if not(name.startswith('assets/minecraft/blockstates/') and name.endswith('.json')):continue
  data=json.loads(u.read(name));key=modern_blockstate_name(pathlib.PurePosixPath(name).stem,data)
  # ModelResourceLocation normalizes an empty variant to "normal" in 1.8.
  if 'variants'in data:data['variants']={k or 'normal':applications(x) for k,x in data['variants'].items()}
  if 'variants'in data:write(out/('assets/boop/blockstates/modern/'+key+'.json'),{'variants':data['variants']})
  if 'multipart'in data:
   for part in data['multipart']:
    part['apply']=applications(part['apply'])
    digest=hashlib.sha256(json.dumps(part['apply'],sort_keys=True).encode()).hexdigest()[:20]
    write(out/('assets/boop/blockstates/modern_parts/'+digest+'.json'),{'variants':{'normal':part['apply']}})
    part['baked']='boop:modern_parts/'+digest+'#normal'
  states[key]=data
 for native,data in native_entity_models().items():
  for directory in ('assets/boop/models/block/modern/','assets/boop/models/modern/block/'):
   path=out/(directory+native+'.json')
   if not path.exists():write(path,data)
 texture_records=[]
 for name in sorted(textures):
  source='assets/minecraft/textures/'+name+'.png';data=None
  for archive,names,key in [(u,un,source),(v,vn,source.replace('/textures/blocks/','/textures/block/'))]:
   if key in names:data=archive.read(key);break
  if data is None:missing.append(source);continue
  target='assets/boop/textures/modern/'+name+'.png';write(out/target,data);texture_records.append('boop:modern/'+name)
  if key+'.mcmeta'in names:write(out/(target+'.mcmeta'),archive.read(key+'.mcmeta'))
 write(out/'assets/boop/via/modern-block-visuals.json',{'schema':1,'blockstates':states,'textures':texture_records})
 report=json.loads(pathlib.Path(a.blocks).read_text('utf8'));registry=[]
 for name,block in report.items():
  for state in block['states']:
   sid=state['id']
   while len(registry)<=sid:registry.append(None)
   registry[sid]=[name.removeprefix('minecraft:'),state.get('properties',{})]
 write(out/'assets/boop/via/blockstates-26.3.json',registry)
 src=pathlib.Path(a.entities);index=json.loads((src/'index.json').read_text());assert len(index)==len(set(index.values()))
 for file in index.values():write(out/('assets/boop/via/entity_models/'+file),(src/file).read_bytes())
 write(out/'assets/boop/via/entity_models/index.json',index)
 entity_pngs=[n for n in vn if n.startswith('assets/minecraft/textures/entity/') and n.endswith('.png') and '/equipment/'not in n]
 by_base={}
 for n in sorted(entity_pngs):by_base.setdefault(pathlib.PurePosixPath(n).stem,[]).append(n)
 overrides={'frog':'frog_temperate','axolotl':'axolotl_lucy','turtle':'turtle','polar_bear':'polarbear','elder_guardian':'guardian_elder','llama':'llama_creamy','trader_llama':'llama_creamy','parrot':'parrot_red_blue','sulfur_cube':'sulfur_cube_outer','glow_squid':'glow_squid','snow_golem':'snow_golem','zombified_piglin':'zombified_piglin',
 'armor_stand':'armorstand','cat':'cat_tabby','chicken':'chicken_temperate','cow':'cow_temperate','pig':'pig_temperate','rabbit':'rabbit_brown','horse':'horse_brown','skeleton_horse':'horse_skeleton','zombie_horse':'horse_zombie','mooshroom':'mooshroom_red','magma_cube':'magmacube','ender_dragon':'dragon','cushion':'red_cushion','shulker_bullet':'spark','wither_skull':'wither','tropical_fish':'tropical_a'}
 aliases={'camel_husk':'camel','parched':'skeleton','husk':'zombie','stray':'skeleton','bogged':'bogged','elder_guardian':'elder_guardian','zombie_nautilus':'zombie_nautilus','pufferfish':'pufferfish_small','tropical_fish':'tropical_fish_small'}
 kinds=list(json.loads((pathlib.Path(a.blocks).parent/'registries.json').read_text())['minecraft:entity_type']['entries'])
 catalog={};unmatched=[]
 for kind in kinds:
  kind=kind.removeprefix('minecraft:');model=kind+'#main'
  if model not in index:model=aliases.get(kind,kind)+'#main'
  if model not in index:continue
  choices=by_base.get(overrides.get(kind,kind),[])
  if not choices:
   choices=[n for n in sorted(entity_pngs) if n.rsplit('/',1)[-1]==kind+'.png']
  if not choices:unmatched.append(kind);continue
  texture=choices[0];resource='boop:modern/'+texture.removeprefix('assets/minecraft/textures/')
  write(out/('assets/boop/textures/modern/'+texture.removeprefix('assets/minecraft/textures/')),v.read(texture))
  catalog[kind]={'model':index[model],'texture':resource,'layer':model}
  baby=model.replace('#main','_baby#main')
  if baby in index:
   catalog[kind]['babyModel']=index[baby]
   baby_texture=texture.removesuffix('.png')+'_baby.png'
   if baby_texture in vn:
    write(out/('assets/boop/textures/modern/'+baby_texture.removeprefix('assets/minecraft/textures/')),v.read(baby_texture))
    catalog[kind]['babyTexture']='boop:modern/'+baby_texture.removeprefix('assets/minecraft/textures/')
 write(out/'assets/boop/via/modern-entities.json',{'schema':1,'entities':catalog,'layers':len(index)})
 manifest={'sourceUnfair':a.unfair,'sourceVanilla':a.vanilla,'blockstates':len(states),'blockModels':len(models),'blockTextures':len(texture_records),'registryStates':len(registry),'entityModelLayers':len(index),'entityBindings':len(catalog),'unmatchedEntityTextures':unmatched,'missingTextures':missing}
 write(out/'assets/boop/via/modern-world-import.json',manifest)
 print(json.dumps(manifest,ensure_ascii=False))
if __name__=='__main__':main()
