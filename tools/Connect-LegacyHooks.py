from pathlib import Path
import re

root=Path(__file__).resolve().parents[1]
def edit(path, transform):
    p=root/path
    p.write_text(transform(p.read_text(encoding='utf-8-sig')),encoding='utf-8')

# A single Windows session bridge also serves lyrics and the sound visualizer.
for module in ('render/SoundBasVisual.java','render/lyrics/KineticLyrics.java'):
    edit('src/legacy/java/dev/darkvisuals/modules/impl/'+module,
         lambda s:s.replace('import dev.darkvisuals.client.util.media.NowPlayingBridge;',
                             'import com.example.darkiridium.client.media.NowPlayingBridge;'))

for path in ('client/util/renderer/Render3D.java','modules/impl/render/DamageParticles.java',
             'modules/impl/render/WorldParticles.java'):
    edit('src/legacy/java/dev/darkvisuals/'+path,lambda s:
        re.sub(r'\(\((?:dev\.darkvisuals\.mixin\.accessors\.)?IWorldRenderer\) mc\.levelRenderer\)\s*\.getFrustum\(\)\.isVisible\(',
               'dev.darkvisuals.compat.LegacyWorldHooks.visible(',s))

# Convert annotation strings as well as Java references. Injections whose signatures
# changed between versions are adapted separately against the 1.21.11 methods.
classes={}; members={}; owner=None
for line in (root/'build/legacy-migration/migration.tiny').read_text().splitlines()[1:]:
    parts=line.split('\t')
    if parts[0]=='c': owner=parts[1]; classes[owner]=parts[2]
    elif len(parts)>4 and parts[1] in ('m','f'):
        members[(owner,parts[3])]=parts[4]
reverse={v:k for k,v in classes.items()}
def descriptor(text):
    match=re.match(r'L([^;]+);([^(:]+)(.*)',text)
    if match:
        old,name,tail=match.groups()
        text='L'+classes.get(old,old)+';'+members.get((old,name),name)+tail
    return re.sub(r'L([^;]+);',lambda m:'L'+classes.get(m[1],m[1])+';',text)
selected=['AttackEventMixin','ClientPlayerInteractionManagerMixin','AutoSprintMixin',
          'BossBarHudMixin','ClientWorldPropertiesMixin','CameraMixin',
          'EntityRendererNameProtectMixin','PlayerListHudNameProtectMixin',
          'ChatHudNameProtectMixin','HandledScreenMixin','HitSoundMixin',
          'ParticleManagerMixin','InGameOverlayRendererMixin','TntCameraShakeMixin',
          'CustomGlintStrengthMixin','ChatInputSuggestorMixin','UserTabPlayerListMixin',
          'UserTabNameTagMixin','UserTabTextDisplayMixin','SelfNameTagMixin',
          'PlayerEmoteRenderStateMixin','PlayerEmoteModelMixin','PlayerEmoteRendererMixin',
          'LimbAnimatorMixin','MixinCapeFeatureRenderer','ItemEntityRendererMixin',
          'HeldItemRendererMixin','ItemRendererMixin','LivingEntityRendererMixin',
          'HitColorTintState','FeatureRendererMixin','ArmorFeatureRendererMixin',
          'EntityRenderDispatcherMixin','BlockEntityRenderDispatcherMixin','InventoryScreenMixin']
dest=root/'src/legacy/java/dev/darkvisuals/mixin'
for name in selected:
    source=root/'build/legacy-migration/sources/dev/darkvisuals/mixin'/f'{name}.java'
    if not source.exists(): continue
    s=source.read_text(encoding='utf-8-sig')
    imports=dict(re.findall(r'import ([\w.]+);',s)) if False else {}
    for imp in re.findall(r'import ([\w.]+);',s): imports[imp.rsplit('.',1)[-1]]=imp.replace('.','/')
    target=re.search(r'@Mixin\((?:value\s*=\s*)?(\w+)(?:\.\w+)*\.class',s)
    old=reverse.get(imports.get(target[1],''),'') if target else ''
    s=re.sub(r'"(L[^"\n]+;[^"\n]*)"',lambda m:'"'+descriptor(m[1])+'"',s)
    s=re.sub(r'(method\s*=\s*)"([^"(]+)([^"\n]*)"',
             lambda m:m[1]+'"'+members.get((old,m[2]),m[2])+re.sub(r'L([^;]+);',lambda c:'L'+classes.get(c[1],c[1])+';',m[3])+'"',s)
    s=re.sub(r'(@(?:Accessor|Invoker)\()"([^"]+)"',lambda m:m[1]+'"'+members.get((old,m[2]),m[2])+'"',s)
    s=s.replace('com.mojang.blaze3d.systems.RenderSystem','dev.darkvisuals.compat.RenderSystem')
    s=s.replace('net.minecraft.resources.ResourceLocation','net.minecraft.resources.Identifier')
    s=s.replace('getGameProfile().getName()','getGameProfile().name()')
    s=s.replace('new Matrix4fStack(16)','new Matrix4fStack(16)')
    for before,after in [('ShaderProgramKeys','ShaderProgramKeys'),('BufferRenderer','BufferRenderer')]:
        s=s.replace('net.minecraft.client.render.'+before,'dev.darkvisuals.compat.'+after)
    (dest/f'{name}.java').write_text(s,encoding='utf-8')
print(f'Staged {len(selected)} gameplay adapters')
