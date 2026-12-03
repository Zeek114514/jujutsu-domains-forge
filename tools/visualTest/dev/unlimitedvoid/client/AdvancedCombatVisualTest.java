package dev.unlimitedvoid.client;

import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.JujutsuNpc;
import dev.unlimitedvoid.server.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.function.Consumer;

/** Actual focused Shrine damage, held input, destructive corridor and vanilla block protection. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class AdvancedCombatVisualTest {
 static int shrineCuts,shrineHits,oldWinds;static boolean started;static int warmup,ticks,checks,peak;static Husk focused,ordinary,onBeam,outside;static float focusStart,ordinaryStart;static int chantTick,releaseVoiceTick,chantCount,releaseVoiceCount; static final java.util.Set<String> subtitles=new java.util.LinkedHashSet<>();
 static void check(boolean ok,String message){if(!ok)throw new AssertionError("ADVANCED_COMBAT_FAIL "+message);checks++;LogUtils.getLogger().info("ADVANCED_COMBAT_PASS {}",message);}
 static void server(Minecraft mc,Consumer<ServerPlayer> action){mc.getSingleplayerServer().execute(()->{try{action.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0));}catch(Throwable error){LogUtils.getLogger().error("ADVANCED_COMBAT_FAIL",error);mc.execute(mc::stop);}});}
 static Husk dummy(ServerPlayer p,double x,double y,double z){var h=new Husk(EntityType.HUSK,p.serverLevel());h.moveTo(x,y,z,0,0);h.setNoAi(true);h.setNoGravity(true);h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);h.setHealth(1024);h.getPersistentData().putDouble("uv_cursed_energy",1000000);p.serverLevel().addFreshEntity(h);return h;}
 static dev.unlimitedvoid.network.DomainNetwork.DomainState shrine(ServerPlayer p){return DomainService.snapshot(p).stream().filter(d->d.kind()==DomainKind.SHRINE).findFirst().orElseThrow();}
 @SubscribeEvent public static void sound(net.minecraftforge.client.event.sound.PlaySoundEvent e){if(!Boolean.getBoolean("uv.advancedCombatTest")||e.getSound()==null)return;String id=e.getSound().getLocation().getPath();if(ticks>=170&&ticks<=280){if(id.equals("shrine_cut"))shrineCuts++;if(id.equals("shrine_hit"))shrineHits++;if(id.equals("slash_wind"))oldWinds++;}if(id.equals("purple_kyoshiki")){chantCount++;chantTick=ticks;}if(id.equals("purple_murasaki")){releaseVoiceCount++;releaseVoiceTick=ticks;}}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
  if(!Boolean.getBoolean("uv.advancedCombatTest")||event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();GLFW.glfwHideWindow(mc.getWindow().getWindow());
  if(!started&&mc.screen instanceof TitleScreen){started=true;mc.createWorldOpenFlows().createFreshLevel("Advanced-Combat-QA-"+System.currentTimeMillis(),new LevelSettings("Advanced Combat QA",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(12345,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());}
  if(mc.player==null||mc.level==null||mc.screen!=null)return;if(warmup++<200){if(warmup==1)mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);return;}ticks++;
  if(ticks==10)server(mc,p->{
   p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);p.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,p.server);p.serverLevel().setDayTime(6000);p.teleportTo(p.serverLevel(),0,-60,-24,0,0);p.setNoGravity(true);
   for(var mob:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(256)))mob.discard();
   check(!DomainService.shrineSettings(p,1,2),"cannot control a Shrine not owned by player");check(DomainService.generate(p,DomainKind.SHRINE,new net.minecraft.world.phys.Vec3(0,-59,0),new net.minecraft.world.phys.Vec3(0,0,1))==1,"isolated Shrine starts");
   focused=dummy(p,0,-60,-12);ordinary=dummy(p,4,-60,-12);
   check(!DomainService.shrineSettings(p,Float.NaN,2)&&!DomainService.shrineSettings(p,5,2)&&!DomainService.shrineSettings(p,1,6),"invalid speeds and multipliers rejected");
   check(DomainService.shrineSettings(p,1,3),"speed and focus multiplier configured");DomainService.shrineControl(p,0);check(shrine(p).focus()==focused.getId(),"server ray selects visible target");
  });
  if(ticks==165)mc.options.hideGui=true;
  if(ticks==180)server(mc,p->{focusStart=focused.getHealth();ordinaryStart=ordinary.getHealth();});
  if(ticks>=180&&ticks<=280){peak=Math.max(peak,ShrineRenderer.slashCount);if(ticks%2==0)Screenshot.grab(mc.gameDirectory,String.format(java.util.Locale.ROOT,"slashes-%04d.png",(ticks-180)/2),mc.getMainRenderTarget(),c->{});}
  if(ticks==230)server(mc,p->{float f=focusStart-focused.getHealth(),o=ordinaryStart-ordinary.getHealth();check(f>o*2.4&&f<o*3.6,"three-times focus increases actual hit frequency");check(DomainService.shrineSettings(p,4,5),"maximum speed and focus accepted");});
  if(ticks==260){var d=VoidClient.renderStates().stream().filter(x->x.kind()==DomainKind.SHRINE).findFirst().orElseThrow();check(d.slashSpeed()==4&&d.focusMultiplier()==5&&d.focus()==focused.getId(),"speed focus and multiplier reach client renderer");check(peak>0,"native curved slash field renders");Screenshot.grab(mc.gameDirectory,"shrine-fast-focus.png",mc.getMainRenderTarget(),c->{});}
  if(ticks==280){check(shrineCuts>5&&shrineHits>0,"new dedicated rapid cuts and slicing impacts dispatched");check(oldWinds==0,"old broad wind sound removed from Shrine field");}
  if(ticks==285)server(mc,p->{DomainService.clearGenerated(p);focused.discard();ordinary.discard();});
  if(ticks>=350&&ticks<=555){
   var caption=LimitlessClient.purpleSubtitle(mc.player.getUUID(),mc.level.getGameTime());
   if(caption!=null&&caption.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text)subtitles.add(text.getKey());
  }
  if(ticks==340)mc.options.hideGui=false;
  if(ticks==340)server(mc,p->{
   check(TechniqueLoadoutService.change(p,TechniqueForm.GOJO),"Gojo loadout enabled for held Purple input");p.teleportTo(p.serverLevel(),0,-55,0,0,0);LimitlessService.reset(p);
   for(int x=-10;x<=10;x++)for(int y=-60;y<=-40;y++)p.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(x,y,24),net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
   p.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(0,-54,18),net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState());
   onBeam=dummy(p,0,-55,30);outside=dummy(p,12,-55,30);DomainConfig.LIMITLESS_TERRAIN.set(false);DomainConfig.PURPLE_200_TERRAIN.set(true);
  });
  if(ticks==350){var key=com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_C);KeyMapping.set(key,true);KeyMapping.click(key);}
  if(ticks==353)server(mc,p->check(LimitlessService.snapshot(p).stream().anyMatch(s->s.owner().equals(p.getUUID())&&s.phase()==Purple200.PREPARING),"initial press enters neutral preparation, never ordinary Purple"));
  if(ticks>=352&&ticks<=477){for(var effect:LimitlessClient.effects())if(effect.state.owner().equals(mc.player.getUUID())&&effect.state.kind()==LimitlessKind.PURPLE)check(effect.state.phase()!=0,"held input never renders ordinary Purple charge");}
  if(ticks==355){var pose=LimitlessClient.pose(mc.player.getUUID());check(pose!=null&&pose.empowered(),"first frames use shared preparation pose");Screenshot.grab(mc.gameDirectory,"purple-press-preparation.png",mc.getMainRenderTarget(),c->{});}
  if(ticks==390){check(LimitlessClient.pose(mc.player.getUUID())!=null&&LimitlessClient.pose(mc.player.getUUID()).empowered(),"held C enters two-hand empowered charge");Screenshot.grab(mc.gameDirectory,"purple200-first-person-charge.png",mc.getMainRenderTarget(),c->{});}
  if(ticks==400){mc.options.hideGui=true;mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);}
  if(ticks>=352&&ticks<=550)Screenshot.grab(mc.gameDirectory,String.format(java.util.Locale.ROOT,"purple200-%04d.png",ticks-352),mc.getMainRenderTarget(),c->{});
  if(ticks==465)server(mc,p->{var state=LimitlessService.snapshot(p).stream().filter(s->s.owner().equals(p.getUUID())&&s.kind()==LimitlessKind.PURPLE).findFirst().orElseThrow();check(state.phase()==Purple200.CHARGING,"does not fire automatically while held");});
  if(ticks==478){KeyMapping.set(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_C),false);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);}
  if(ticks==485)server(mc,p->check(LimitlessService.snapshot(p).stream().anyMatch(s->s.owner().equals(p.getUUID())&&s.phase()==Purple200.FLYING),"release launches fully charged straight Purple"));
  if(ticks==540)server(mc,p->{
   check(p.serverLevel().getBlockState(new net.minecraft.core.BlockPos(0,-54,24)).isAir(),"empowered beam destroys building center with normal terrain toggle disabled");
   check(!p.serverLevel().getBlockState(new net.minecraft.core.BlockPos(10,-54,24)).isAir(),"blocks outside beam corridor preserved");check(p.serverLevel().getBlockState(new net.minecraft.core.BlockPos(0,-54,18)).is(net.minecraft.world.level.block.Blocks.BEDROCK),"unbreakable bedrock preserved");
   check(onBeam.getHealth()<800,"beam applies double-power damage");check(outside.getHealth()==1024,"outside target not hit");
  });
  if(ticks==555){check(chantCount==1&&chantTick>=356&&chantTick<478,"Gojo chant dispatched once during charge");check(releaseVoiceCount==1&&releaseVoiceTick>=478&&releaseVoiceTick<490,"Gojo release voice dispatched once after release");check(subtitles.stream().toList().equals(java.util.List.of("subtitle.unlimitedvoid.purple200.chant.1","subtitle.unlimitedvoid.purple200.chant.2","subtitle.unlimitedvoid.purple200.chant.3","subtitle.unlimitedvoid.purple200.chant.4","subtitle.unlimitedvoid.purple200.release")),"four subtitles and release line appear in order");Screenshot.grab(mc.gameDirectory,"purple200-destruction.png",mc.getMainRenderTarget(),c->{});}
  if(ticks==560)server(mc,p->{LimitlessService.reset(p);LimitlessService.beginPurpleHold(p);});
  if(ticks==562)server(mc,p->LimitlessService.releasePurple(p));
  if(ticks==570)server(mc,p->{check(LimitlessService.snapshot(p).stream().anyMatch(s->s.owner().equals(p.getUUID())&&s.phase()==0&&s.charge()==70&&s.blastRadius()==0),"quick release preserves ordinary Purple");LimitlessService.nullify(p.getUUID());check(!LimitlessService.casting(p.getUUID()),"cancel removes held player charge");});
  if(ticks==580){check(LimitlessClient.purpleSubtitle(mc.player.getUUID(),mc.level.getGameTime())==null,"no stale subtitle on the ordinary cast");LogUtils.getLogger().info("ADVANCED_COMBAT_TEST_COMPLETE checks={}",checks);mc.stop();}
 }
}
