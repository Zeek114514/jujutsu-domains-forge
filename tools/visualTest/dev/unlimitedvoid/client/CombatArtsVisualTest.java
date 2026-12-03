package dev.unlimitedvoid.client;

import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.*;
import dev.unlimitedvoid.server.*;
import dev.unlimitedvoid.network.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class CombatArtsVisualTest {
    private static boolean started;private static int warmup,ticks,checks,flashSounds,autoAmpHits;private static JujutsuNpc gojo,sukuna;private static TojiEntity toji;private static Husk victim;private static float health;private static BlockPos wall;private static net.minecraft.nbt.CompoundTag orphan;
    private static void check(boolean ok,String text){if(!ok)throw new AssertionError("COMBAT_ARTS_FAIL "+text);checks++;LogUtils.getLogger().info("COMBAT_ARTS_PASS {}",text);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action){mc.getSingleplayerServer().execute(()->{try{action.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0));}catch(Throwable error){LogUtils.getLogger().error("COMBAT_ARTS_FAIL",error);mc.execute(mc::stop);}});}
    private static void key(int code){var k=com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(code);KeyMapping.click(k);}
    private static Husk husk(ServerPlayer p,double z){var h=new Husk(EntityType.HUSK,p.serverLevel());h.moveTo(0,-60,z,180,0);h.setNoAi(true);h.setNoGravity(true);h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);h.setHealth(1024);p.serverLevel().addFreshEntity(h);return h;}
    private static JujutsuNpc npc(ServerPlayer p,EntityType<JujutsuNpc> type,double x,double z){var n=type.create(p.serverLevel());n.moveTo(x,-60,z,180,0);n.setNoAi(true);p.serverLevel().addFreshEntity(n);return n;}
    @SubscribeEvent public static void sound(net.minecraftforge.client.event.sound.PlaySoundEvent e){if(Boolean.getBoolean("uv.combatArtsTest")&&e.getSound()!=null&&e.getSound().getLocation().getPath().equals("black_flash"))flashSounds++;}
    @SubscribeEvent public static void damage(net.minecraftforge.event.entity.living.LivingDamageEvent e){if(Boolean.getBoolean("uv.combatArtsTest")&&ticks>=610&&e.getEntity() instanceof JujutsuNpc gojo&&gojo.isGojo()&&e.getSource().getEntity() instanceof JujutsuNpc n&&!n.isGojo()&&CombatArtsService.amplification(n))autoAmpHits++;}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("uv.combatArtsTest")||event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();GLFW.glfwHideWindow(mc.getWindow().getWindow());
        if(!started&&mc.screen instanceof TitleScreen){started=true;mc.createWorldOpenFlows().createFreshLevel("Combat-Arts-QA-"+System.currentTimeMillis(),new LevelSettings("Combat Arts QA",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(12345,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());}
        if(mc.player==null||mc.level==null)return;if(!started||warmup<160){if(mc.screen==null){warmup++;if(warmup==1)mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);}return;}ticks++;
        if(ticks==10)server(mc,p->{p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);p.serverLevel().setDayTime(6000);p.teleportTo(p.serverLevel(),0,-60,-3,0,0);p.setNoGravity(true);for(var m:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(100)))m.discard();gojo=npc(p,DomainEntities.STUDENT_GOJO.get(),0,0);sukuna=npc(p,DomainEntities.SUKUNA_16.get(),0,2);victim=husk(p,6);});
        if(ticks==20)server(mc,p->{
            sukuna.getPersistentData().putLong("uv_flash_ready",p.level().getGameTime()+1000);health=gojo.getHealth();check(!gojo.hurt(sukuna.damageSources().mobAttack(sukuna),20)&&gojo.getHealth()==health,"Infinity blocks an unamplified close strike");
            check(CombatArtsService.amplify(sukuna),"Sukuna explicitly activates amplification");gojo.invulnerableTime=0;check(gojo.hurt(sukuna.damageSources().mobAttack(sukuna),20)&&gojo.getHealth()<health,"amplified real contact penetrates Infinity");
            check(!FugaService.request(sukuna)&&!NpcTechniqueService.start(sukuna,LimitlessKind.BLUE,gojo,false)&&!SukunaCombatService.startSlash(sukuna,gojo),"amplification disables innate casts and slashes");CombatArtsService.stopAmplification(sukuna);check(!CombatArtsService.amplify(sukuna),"amplification cannot bypass cooldown by toggling");
        });
        if(ticks==35)key(GLFW.GLFW_KEY_G);
        if(ticks==45)server(mc,p->{check(CombatArtsService.amplification(p),"real G key enables server-owned amplification");LimitlessService.reset(p);LimitlessService.request(p,LimitlessKind.BLUE);FugaService.request(p);check(LimitlessService.snapshot(p).isEmpty()&&!FugaService.casting(p.getUUID()),"player innate techniques also blocked during amplification");});
        if(ticks==50)key(GLFW.GLFW_KEY_G);
        if(ticks==65)server(mc,p->check(!CombatArtsService.amplification(p),"G toggles amplification off"));
        if(ticks==70)server(mc,p->{boolean old=DomainConfig.SURVIVAL_PROGRESSION.get();DomainConfig.SURVIVAL_PROGRESSION.set(true);p.setGameMode(GameType.SURVIVAL);ProgressionService.data(p).putFloat("Energy",10);check(!CombatArtsService.simple(p)&&!CombatArtsService.guarded(p),"insufficient cursed energy does not create a free defense");ProgressionService.data(p).putFloat("Energy",100);check(ProgressionService.spendSupport(p,20)&&ProgressionService.data(p).getFloat("Energy")==80,"support ability consumes real survival energy");p.setGameMode(GameType.CREATIVE);DomainConfig.SURVIVAL_PROGRESSION.set(old);});
        if(ticks==80)key(GLFW.GLFW_KEY_B);
        if(ticks==95)server(mc,p->{check(CombatArtsService.guarded(p),"real B key starts Simple Domain");p.setGameMode(GameType.SURVIVAL);p.setHealth(20);p.invulnerableTime=0;p.hurt(victim.damageSources().mobAttack(victim),4);check(p.getHealth()<20,"Simple Domain does not block ordinary melee");p.setGameMode(GameType.CREATIVE);check(CombatArtsService.absorb(p,60)&&CombatArtsService.absorb(p,40)&&!CombatArtsService.guarded(p),"finite Simple Domain strength is exhausted");});
        if(ticks==105)server(mc,p->{check(DomainService.generate(p,DomainKind.VOID,new net.minecraft.world.phys.Vec3(0,-59,0),new net.minecraft.world.phys.Vec3(0,0,1))==1,"actual enemy-capturing Void starts");});
        if(ticks==140)server(mc,p->{p.teleportTo(p.serverLevel(),0,-60,4,0,0);float before=victim.getHealth();p.getPersistentData().putLong("uv_flash_demo",p.level().getGameTime()+200);victim.invulnerableTime=0;victim.hurt(p.damageSources().playerAttack(p),20);float damage=before-victim.getHealth();check(damage>35&&damage<55,"primed landed melee receives Black Flash multiplier");check(p.hasEffect(CursedToolEffects.BLACK_FLASH_FOCUS.get())&&victim.hasEffect(CursedToolEffects.BLACK_FLASH_IMPACT.get()),"landed Black Flash synchronizes focus and impact effects");before=victim.getHealth();victim.invulnerableTime=0;victim.hurt(p.damageSources().playerAttack(p),20);check(before-victim.getHealth()<30,"Black Flash cooldown prevents immediate repeated criticals");sukuna.removeEffect(CursedToolEffects.BLACK_FLASH_FOCUS.get());sukuna.getPersistentData().remove("uv_flash_ready");sukuna.beginSlash(victim.getUUID(),false);sukuna.getPersistentData().putLong("uv_flash_demo",p.level().getGameTime()+100);victim.invulnerableTime=0;victim.hurt(sukuna.damageSources().mobAttack(sukuna),20);check(!sukuna.hasEffect(CursedToolEffects.BLACK_FLASH_FOCUS.get()),"remote Dismantle cannot proc Black Flash");sukuna.cancelPunch();});
        if(ticks>=141&&ticks<=149)Screenshot.grab(mc.gameDirectory,"black-flash-"+ticks+".png",mc.getMainRenderTarget(),c->{});
        if(ticks==144)check(mc.level.getEntity(victim.getId()) instanceof LivingEntity l&&l.hasEffect(CursedToolEffects.BLACK_FLASH_IMPACT.get())&&CombatArtsClient.arcsRendered>0,"observer receives effect and actually renders Black Flash arcs");
        if(ticks==170){check(mc.level.getEntity(victim.getId()) instanceof LivingEntity l&&!l.hasEffect(CursedToolEffects.BLACK_FLASH_IMPACT.get())&&CombatArtsClient.arcsRendered==0,"brief impact expires on observing client without lingering arcs");check(flashSounds==1,"dedicated Black Flash impact sound plays once");server(mc,p->{toji=DomainEntities.TOJI.get().create(p.serverLevel());toji.moveTo(3,-60,-1,180,0);toji.setNoAi(true);p.serverLevel().addFreshEntity(toji);toji.equipWeapon(0);check(toji.storedWeapons()==2,"curse stores two real weapons while one is held");toji.getMainHandItem().setHoverName(net.minecraft.network.chat.Component.literal("QA spear"));toji.equipWeapon(1);net.minecraft.world.item.ItemStack spear=net.minecraft.world.item.ItemStack.EMPTY;for(int i=0;i<9;i++)if(toji.vault().getItem(i).is(DomainItems.INVERTED_SPEAR.get()))spear=toji.vault().removeItemNoUpdate(i);check(spear.hasCustomHoverName(),"switching preserves actual weapon metadata");toji.equipWeapon(0);check(toji.getMainHandItem().is(DomainItems.SPLIT_SOUL_KATANA.get()),"removed weapon cannot be conjured again");toji.vault().addItem(spear);var tag=new net.minecraft.nbt.CompoundTag();toji.save(tag);var loaded=(TojiEntity)EntityType.loadEntityRecursive(tag,p.serverLevel(),e->e);check(loaded.storedWeapons()==2&&loaded.getMainHandItem().is(DomainItems.SPLIT_SOUL_KATANA.get()),"vault and held weapon survive save reload");});}
        if(ticks==178)NpcControlNetwork.request(toji.getId(),9);
        if(ticks==183)Screenshot.grab(mc.gameDirectory,"toji-management.png",mc.getMainRenderTarget(),c->{});
        if(ticks==185)NpcControlNetwork.request(toji.getId(),11);
        if(ticks==198){check(mc.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu&&mc.screen!=null,"real curse inventory menu reaches client");Screenshot.grab(mc.gameDirectory,"toji-vault.png",mc.getMainRenderTarget(),c->{});mc.player.closeContainer();}
        if(ticks==205)server(mc,p->{p.teleportTo(p.serverLevel(),victim.getX(),victim.getY(),victim.getZ()-2,0,0);p.getPersistentData().putLong("uv_flash_demo",p.level().getGameTime()+200);victim.invulnerableTime=0;health=victim.getHealth();});
        if(ticks==210){var mouse=com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_LEFT);KeyMapping.click(mouse);}
        if(ticks==220)server(mc,p->{check(victim.getHealth()<health-2,"real vanilla mouse attack triggers charged player Black Flash");check(p.getPersistentData().getLong("uv_full_swing")>p.level().getGameTime()-20,"vanilla attack event captures full swing before reset");victim.teleportTo(0,-60,6);victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.teleportTo(p.serverLevel(),0,-60,4,0,0);});
        if(ticks==360)server(mc,p->{check(DomainService.isCaptive(victim.getUUID()),"Void actually captures victim before defense");check(CombatArtsService.simple(victim)&&!DomainService.isCaptive(victim.getUUID()),"Simple Domain frees stasis without opening physical barrier");health=victim.getHealth();});
        if(ticks==380)server(mc,p->{check(!DomainService.isCaptive(victim.getUUID())&&victim.getHealth()==health,"Simple Domain suppresses ongoing Void sure-hit");victim.teleportTo(4,-60,6);});
        if(ticks==395)server(mc,p->{check(!CombatArtsService.guarded(victim)&&DomainService.isCaptive(victim.getUUID()),"leaving array cancels defense and Void resumes");DomainService.clearGenerated(p);});
        if(ticks==440){key(GLFW.GLFW_KEY_R);}
        if(ticks==450){check(mc.screen instanceof ArenaSetupScreen,"R opens actual arena selection screen");Screenshot.grab(mc.gameDirectory,"arena-selection.png",mc.getMainRenderTarget(),c->{});CombatArtsNetwork.arena(0,6,6,1,1,false);}
        if(ticks==465)server(mc,p->{var actors=ArenaService.actors(p);check(actors.size()==2&&NpcControlService.team(actors.get(0))!=NpcControlService.team(actors.get(1)),"arena packet creates selected opposing teams");for(var actor:actors)actor.setNoAi(true);check(!ArenaService.start(p,0,0,7,1,false),"invalid roster rejected without additional spawns");wall=BlockPos.containing(actors.get(0).position());var eventBreak=new net.minecraftforge.event.level.BlockEvent.BreakEvent(p.serverLevel(),wall,Blocks.STONE.defaultBlockState(),p);check(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(eventBreak),"arena terrain-off rule cancels real break event");var a=actors.get(0);orphan=new net.minecraft.nbt.CompoundTag();a.save(orphan);var b=actors.get(1);b.invulnerableTime=0;b.hurt(a.damageSources().mobAttack(a),10000);});
        if(ticks==485){check(ArenaSetupScreen.status.contains("红方胜利")&&ArenaSetupScreen.status.contains("击败 1"),"victory and real damage kill statistics reach client");Screenshot.grab(mc.gameDirectory,"arena-result.png",mc.getMainRenderTarget(),c->{});mc.setScreen(null);server(mc,p->{check(ArenaService.result(p).contains("胜利"),"arena automatically resolves victory");ArenaService.clear(p);check(ArenaService.actors(p).isEmpty()&&toji.isAlive(),"clear removes only arena actors, preserves existing Toji");});}
        if(ticks==495)server(mc,p->{var stale=EntityType.loadEntityRecursive(orphan.copy(),p.serverLevel(),e->e);check(stale!=null&&!p.serverLevel().addFreshEntity(stale),"stale saved arena actor cannot reappear after cleanup");});
        if(ticks==500)server(mc,p->{gojo.discard();sukuna.discard();victim.discard();toji.teleportTo(40,-60,-30);});
        if(ticks==510)server(mc,p->{check(ArenaService.start(p,0,6,1,1,true),"terrain-enabled match starts separately");var actors=ArenaService.actors(p);for(var a:actors)a.setNoAi(true);var caster=(JujutsuNpc)actors.get(0);var target=actors.get(1);wall=new BlockPos(0,-59,11);var mid=caster.position().lerp(target.position(),.5);wall=BlockPos.containing(mid.x,-59,mid.z);p.serverLevel().setBlockAndUpdate(wall,Blocks.STONE_BRICKS.defaultBlockState());check(!ArenaService.terrainForbidden(p.serverLevel(),net.minecraft.world.phys.Vec3.atCenterOf(wall)),"terrain-enabled arena does not alter global protection config");check(NpcTechniqueService.start(caster,LimitlessKind.BLUE,target,false),"arena NPC launches real Blue");});
        if(ticks==580)server(mc,p->{check(p.serverLevel().getBlockState(wall).isAir(),"terrain-on match allows NPC spell to break building");ArenaService.clear(p);check(ArenaService.actors(p).isEmpty(),"second match cleans up");});
        if(ticks==590)server(mc,p->{p.getPersistentData().remove("uv_simple_ready");check(CombatArtsService.simple(p),"fresh defense starts for effect lifecycle check");p.removeEffect(CursedToolEffects.SIMPLE_DOMAIN.get());check(!CombatArtsService.guarded(p),"removing synchronized effect also removes hidden protection");});
        if(ticks==600)server(mc,p->{gojo.discard();sukuna.discard();victim.discard();toji.discard();check(ArenaService.start(p,0,3,1,1,false),"uncontrolled Gojo versus Sukuna battle starts");});
        if(ticks==1050)server(mc,p->{check(autoAmpHits>0,"Sukuna AI autonomously amplifies and lands hits through Infinity");ArenaService.clear(p);});
        if(ticks==1070){LogUtils.getLogger().info("COMBAT_ARTS_TEST_COMPLETE checks={}",checks);mc.stop();}
    }
}
