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

/** Native animation capture with automatic low-health triggering and server assertions. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class LastResortVisualTest {
 static boolean started,heardVoice;static int warmup,ticks,checks;static JujutsuNpc gojo;static Husk target;
 static void check(boolean ok,String message){if(!ok)throw new AssertionError("LAST_RESORT_FAIL "+message);checks++;LogUtils.getLogger().info("LAST_RESORT_PASS {}",message);}
 static void server(Minecraft mc,Consumer<ServerPlayer> action){mc.getSingleplayerServer().execute(()->{try{action.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0));}catch(Throwable error){LogUtils.getLogger().error("LAST_RESORT_FAIL",error);mc.execute(mc::stop);}});}
 static int phase(ServerPlayer p){return NpcTechniqueService.snapshot(p).stream().filter(s->s.owner().equals(gojo.getUUID())).mapToInt(LimitlessService.State::phase).findFirst().orElse(-1);}
 @SubscribeEvent public static void sound(net.minecraftforge.client.event.sound.PlaySoundEvent e){if(!Boolean.getBoolean("uv.lastResortTest")||e.getSound()==null||ticks>225)return;String path=e.getSound().getLocation().getPath();if(path.equals("purple_voice")||path.equals("purple_kyoshiki")||path.equals("purple_murasaki"))heardVoice=true;}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
  if(!Boolean.getBoolean("uv.lastResortTest")||event.phase!=TickEvent.Phase.END)return;
  var mc=Minecraft.getInstance();GLFW.glfwHideWindow(mc.getWindow().getWindow());
  if(!started&&mc.screen instanceof TitleScreen){started=true;mc.createWorldOpenFlows().createFreshLevel("Last-Resort-QA-"+System.currentTimeMillis(),new LevelSettings("Last Resort QA",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(12345,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());}
  if(mc.player==null||mc.level==null||mc.screen!=null)return;
  if(warmup++<200){if(warmup==1)mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);return;}ticks++;
  if(ticks==5){mc.options.hideGui=true;mc.options.bobView().set(false);}
  if(ticks==10)server(mc,p->{
   p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);p.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,p.server);p.serverLevel().setDayTime(6000);p.teleportTo(p.serverLevel(),0,-56,-13,0,0);p.setNoGravity(true);
   gojo=DomainEntities.SHINJUKU_GOJO.get().create(p.serverLevel());gojo.moveTo(0,-60,0,180,0);gojo.setYBodyRot(180);gojo.setYHeadRot(180);gojo.setHealth(40);p.serverLevel().addFreshEntity(gojo);
   target=new Husk(EntityType.HUSK,p.serverLevel());target.moveTo(6,-60,0,0,0);target.setNoAi(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);target.setHealth(1024);p.serverLevel().addFreshEntity(target);
  });
  if(ticks==20)server(mc,p->{check(gojo.lastResortUsed()&&phase(p)==LastResortMotion.PHASE,"automatic low-health trigger starts performance");check(NpcTechniqueService.protectedLastResort(gojo),"protection active during ascent");float hp=gojo.getHealth();check(!gojo.hurt(gojo.damageSources().magic(),999)&&gojo.getHealth()==hp,"damage blocked during performance");
   var saved=new net.minecraft.nbt.CompoundTag();gojo.save(saved);var loaded=(JujutsuNpc)EntityType.loadEntityRecursive(saved,p.serverLevel(),e->e);check(loaded!=null&&!loaded.isNoGravity(),"saving mid-performance cannot leave permanent flight on reload");});
  if(ticks==60)server(mc,p->{check(Math.abs(gojo.getY()+52)<.15,"caster rises eight blocks and hovers");check(target.getHealth()==1024,"no premature blast damage");});
  if(ticks==90){check(LimitlessClient.lastResortAge(gojo.getUUID(),0)>50,"client receives rotating hand performance");}
  if(ticks>=16&&ticks<=240)Screenshot.grab(mc.gameDirectory,String.format(java.util.Locale.ROOT,"resort-%04d.png",ticks-16),mc.getMainRenderTarget(),c->{});
  if(ticks==155)server(mc,p->{check(phase(p)==PurpleDetonation.GROWING,"overhead fusion transitions to growing Purple");var state=NpcTechniqueService.snapshot(p).stream().filter(s->s.owner().equals(gojo.getUUID())).findFirst().orElseThrow();check(Math.abs(state.position().y-gojo.getY()-LastResortMotion.FUSION_HEIGHT)<.01,"server blast center remains above caster head");});
  if(ticks==225)check(!heardVoice,"NPC last resort plays no character dialogue");
  if(ticks==205)server(mc,p->{check(phase(p)==PurpleDetonation.BLAST,"growing Purple detonates");check(target.getHealth()<1024,"blast applies actual area damage");check(gojo.isAlive()&&gojo.getHealth()>0,"caster survives own blast");});
  if(ticks==245)server(mc,p->{
   check(!NpcTechniqueService.protectedLastResort(gojo)&&!gojo.isNoGravity(),"normal completion restores gravity and vulnerability");
   int successes=0;for(int roll=0;roll<100;roll++)if(NpcBattleRules.counterDomain(roll))successes++;check(successes==30,"counter domain has exactly thirty percent outcomes");
   var responder=DomainEntities.SHINJUKU_GOJO.get().create(p.serverLevel());responder.moveTo(80,-60,0,0,0);p.serverLevel().addFreshEntity(responder);
   long no=0,yes=0;while(net.minecraft.util.RandomSource.create(no).nextInt(100)<30)no++;while(net.minecraft.util.RandomSource.create(yes).nextInt(100)>=30)yes++;
   p.serverLevel().random.setSeed(no);NpcDomainService.respond(p.serverLevel(),DomainKind.SHRINE,responder.position(),16);check(!DomainService.npcFamilyDomain(p.serverLevel(),DomainKind.VOID),"failed event roll does not counter-expand");
   p.serverLevel().random.setSeed(yes);NpcDomainService.respond(p.serverLevel(),DomainKind.SHRINE,responder.position(),16);check(DomainService.npcFamilyDomain(p.serverLevel(),DomainKind.VOID),"successful event roll counter-expands");DomainService.dismissNpc(responder);responder.discard();
   var cancel=DomainEntities.STUDENT_GOJO.get().create(p.serverLevel());cancel.moveTo(10,-60,10,0,0);cancel.setNoAi(true);p.serverLevel().addFreshEntity(cancel);check(NpcTechniqueService.start(cancel,LimitlessKind.PURPLE,null,true),"cancellation setup");NpcTechniqueService.cancel(cancel);check(!cancel.isNoGravity()&&!NpcTechniqueService.protectedLastResort(cancel),"cancel restores gravity and clears immunity");cancel.discard();
  });
  if(ticks==270){LogUtils.getLogger().info("LAST_RESORT_TEST_COMPLETE checks={}",checks);mc.stop();}
 }
}
