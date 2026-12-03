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

/** Isolated real entity combat and native render checks. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class TojiVisualTest {
 static boolean started;static boolean sawDraw,combatFrame;static int warmup,ticks,checks;static dev.unlimitedvoid.entity.TojiEntity toji,ramp;static JujutsuNpc gojo;static Husk dummy;static float hp;static double start;
 static void check(boolean ok,String message){if(!ok)throw new AssertionError("TOJI_FAIL "+message);checks++;LogUtils.getLogger().info("TOJI_PASS {}",message);}
 static void server(Minecraft mc,Consumer<ServerPlayer> action){mc.getSingleplayerServer().execute(()->{try{action.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0));}catch(Throwable error){LogUtils.getLogger().error("TOJI_FAIL",error);mc.execute(mc::stop);}});}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
  if(!Boolean.getBoolean("uv.tojiTest")||event.phase!=TickEvent.Phase.END)return;
  var mc=Minecraft.getInstance();GLFW.glfwHideWindow(mc.getWindow().getWindow());
  if(!started&&mc.screen instanceof TitleScreen){started=true;mc.createWorldOpenFlows().createFreshLevel("Toji-QA-"+System.currentTimeMillis(),new LevelSettings("Toji QA",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(12345,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());}
  if(mc.player==null||mc.level==null||mc.screen!=null)return;
  if(warmup++<200){if(warmup==1)mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);return;}ticks++;
  if(ticks==10)server(mc,p->{
   p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);p.serverLevel().setDayTime(6000);p.teleportTo(p.serverLevel(),0,-60,-5,0,0);
   toji=DomainEntities.TOJI.get().create(p.serverLevel());toji.moveTo(0,-60,0,0,0);toji.setNoAi(true);p.serverLevel().addFreshEntity(toji);toji.equipWeapon(1);
   gojo=DomainEntities.STUDENT_GOJO.get().create(p.serverLevel());gojo.moveTo(0,-60,2,180,0);gojo.setNoAi(true);p.serverLevel().addFreshEntity(gojo);
   toji.setYRot(180);check(!toji.strike(gojo),"cannot strike enemy behind back");toji.setYRot(0);
   check(toji.getMaxHealth()==850,"physical fighter health");check(!toji.enemy(p),"passive toward player");check(toji.enemy(gojo)&&NpcTechniqueService.enemy(gojo,toji),"mutual targeting");
   check(!toji.strike(gojo),"soul blade blocked by Infinity");toji.equipWeapon(0);check(toji.strike(gojo),"Toji spear pierces Infinity");check(CursedToolCombat.nullified(gojo),"successful NPC hit nullifies technique");
   toji.getPersistentData().putInt("uv_team",1);gojo.getPersistentData().putInt("uv_team",1);check(!toji.enemy(gojo)&&!NpcTechniqueService.enemy(gojo,toji),"same team prevents friendly fire");toji.getPersistentData().putInt("uv_team",0);gojo.discard();
   dummy=new Husk(EntityType.HUSK,p.serverLevel());dummy.moveTo(0,-60,2,180,0);dummy.setNoAi(true);dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000);dummy.setHealth(2000);p.serverLevel().addFreshEntity(dummy);
   toji.equipWeapon(1);dummy.getAttribute(Attributes.ARMOR).setBaseValue(20);dummy.invulnerableTime=0;float before=dummy.getHealth();check(toji.strike(dummy)&&dummy.getHealth()<=before-31,"soul perception bypasses armor");
   toji.setHealth(500);var tag=new net.minecraft.nbt.CompoundTag();toji.save(tag);var loaded=(dev.unlimitedvoid.entity.TojiEntity)EntityType.loadEntityRecursive(tag,p.serverLevel(),e->e);check(loaded!=null&&loaded.getHealth()==500&&loaded.getMainHandItem().is(DomainItems.SPLIT_SOUL_KATANA.get()),"save reload preserves health and weapon");
   toji.equipWeapon(0);dummy.moveTo(0,-60,10,0,0);check(!toji.strike(dummy),"melee cannot damage out of reach");dummy.moveTo(0,-60,2,0,0);
   for(int y=-60;y<=-58;y++)p.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(0,y,1),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
   check(!toji.strike(dummy),"solid wall blocks contact");for(int y=-60;y<=-58;y++)p.serverLevel().removeBlock(new net.minecraft.core.BlockPos(0,y,1),false);
   toji.equipWeapon(1);dummy.getAttribute(Attributes.ARMOR).setBaseValue(0);dummy.moveTo(0,-60,12,0,0);toji.setNoAi(false);toji.setTarget(dummy);hp=dummy.getHealth();start=toji.distanceToSqr(dummy);
  });
  if(ticks>12&&ticks<150&&mc.level.getEntity(toji.getId()) instanceof dev.unlimitedvoid.entity.TojiEntity viewed){if(viewed.drawing())sawDraw=true;if(!combatFrame&&ticks>80&&viewed.attackAge(0)>=6&&viewed.attackAge(0)<=8){combatFrame=true;Screenshot.grab(mc.gameDirectory,"toji-contact-frame.png",mc.getMainRenderTarget(),c->{});}}
  if(ticks==110)server(mc,p->{dummy.moveTo(toji.getX()-1.8,-60,toji.getZ(),0,0);});
  if(ticks==140&&mc.level.getEntity(toji.getId()) instanceof dev.unlimitedvoid.entity.TojiEntity viewed){var clientTarget=mc.level.getEntity(dummy.getId());check(clientTarget instanceof LivingEntity&&viewed.facingTarget((LivingEntity)clientTarget,35),"observing client turns body after target crosses behind");}
  if(ticks==75)server(mc,p->p.teleportTo(p.serverLevel(),4,-60,10,65,0));
  if(ticks==150){check(sawDraw,"weapon drawing synchronizes to client");check(combatFrame,"contact animation uses shared world clock");}
  if(ticks==150)server(mc,p->{check(toji.facingTarget(dummy,30),"server body faces combat target");check(Math.abs(net.minecraft.util.Mth.wrapDegrees(toji.yBodyRot-toji.getYRot()))<1,"body and attack yaw agree");check(toji.getMainHandItem().is(DomainItems.PLAYFUL_CLOUD.get()),"AI switches weapon after drawing");check(toji.distanceToSqr(dummy)<start,"fast pursuit reaches target");check(dummy.getHealth()<hp,"contact-frame melee damages target");check(toji.getHealth()<=500,"no automatic reverse technique healing");
   NpcControlService.stop(toji);toji.getPersistentData().putInt("uv_order",2);hp=dummy.getHealth();
  });
  if(ticks==190)server(mc,p->{check(dummy.getHealth()==hp&&toji.getTarget()==null,"wait order cancels attacks");dummy.discard();
   toji.moveTo(-1.8,-60,0,180,0);toji.setYBodyRot(180);toji.setYHeadRot(180);toji.equipWeapon(0);toji.setNoAi(true);toji.setCustomName(Component.literal("伏黑甚尔"));toji.setCustomNameVisible(true);
   ramp=DomainEntities.RAMPAGING_TOJI.get().create(p.serverLevel());ramp.moveTo(1.8,-60,0,180,0);ramp.setYBodyRot(180);ramp.setYHeadRot(180);ramp.setNoAi(true);ramp.setHealth(300);ramp.equipWeapon(2);ramp.setCustomName(Component.literal("暴走甚尔"));ramp.setCustomNameVisible(true);p.serverLevel().addFreshEntity(ramp);check(ramp.rampaging()&&dev.unlimitedvoid.item.CursedToolItem.cloudForm(ramp.getMainHandItem())==2,"rampage sharpened dual Cloud");p.teleportTo(p.serverLevel(),0,-60,-4.2,0,0);
  });
  if(ticks==200)mc.options.hideGui=true;
  if(ticks==215){check(mc.getEntityRenderDispatcher().getRenderer((dev.unlimitedvoid.entity.TojiEntity)mc.level.getEntity(toji.getId())) instanceof TojiRenderer,"dedicated renderer and supplied skin loaded");Screenshot.grab(mc.gameDirectory,"toji-preview.png",mc.getMainRenderTarget(),c->{});}
  if(ticks==230){LogUtils.getLogger().info("TOJI_TEST_COMPLETE checks={}",checks);mc.stop();}
 }
}
