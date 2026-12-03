package dev.unlimitedvoid.client;

import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.*;
import dev.unlimitedvoid.server.LimitlessService;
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

/** Native held-key, damage, steering, terrain guard, cancellation and sound checks. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class MaximumBlueVisualTest {
    private static boolean started;private static int warmup,ticks,checks,maximumVoices,ordinaryVoices,releaseVoices;
    private static Husk target;private static net.minecraft.world.phys.Vec3 first;
    private static final BlockPos WALL=new BlockPos(0,-59,10),BEDROCK=new BlockPos(0,-59,12),CHEST=new BlockPos(1,-59,12);
    private static void check(boolean ok,String text){if(!ok)throw new AssertionError("MAXIMUM_BLUE_FAIL "+text);checks++;LogUtils.getLogger().info("MAXIMUM_BLUE_PASS {}",text);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action){mc.getSingleplayerServer().execute(()->{try{action.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0));}catch(Throwable error){LogUtils.getLogger().error("MAXIMUM_BLUE_FAIL",error);mc.execute(mc::stop);}});}
    private static LimitlessService.State state(ServerPlayer p){return LimitlessService.snapshot(p).stream().filter(s->s.owner().equals(p.getUUID())).findFirst().orElseThrow();}
    private static void key(boolean down){var key=com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Z);KeyMapping.set(key,down);if(down)KeyMapping.click(key);}
    @SubscribeEvent public static void sound(net.minecraftforge.client.event.sound.PlaySoundEvent e){if(!Boolean.getBoolean("uv.maximumBlueTest")||e.getSound()==null)return;String id=e.getSound().getLocation().getPath();if(id.equals("maximum_blue_voice"))maximumVoices++;if(id.equals("blue_voice"))ordinaryVoices++;if(id.equals("maximum_blue_release"))releaseVoices++;}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("uv.maximumBlueTest")||event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();GLFW.glfwHideWindow(mc.getWindow().getWindow());
        if(!started&&mc.screen instanceof TitleScreen){started=true;mc.createWorldOpenFlows().createFreshLevel("Maximum-Blue-QA-"+System.currentTimeMillis(),new LevelSettings("Maximum Blue QA",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(12345,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());}
        if(mc.player==null||mc.level==null||mc.screen!=null)return;if(warmup++<160){if(warmup==1)mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);return;}ticks++;
        if(ticks==10)server(mc,p->{
            p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);p.serverLevel().setDayTime(6000);p.teleportTo(p.serverLevel(),0,-60,0,0,0);p.setNoGravity(true);
            for(var mob:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(100)))mob.discard();
            for(int x=-18;x<=18;x++)for(int y=-60;y<=-50;y++)for(int z=10;z<=14;z++)p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,z),Blocks.STONE_BRICKS.defaultBlockState());
            p.serverLevel().setBlockAndUpdate(BEDROCK,Blocks.BEDROCK.defaultBlockState());p.serverLevel().setBlockAndUpdate(CHEST,Blocks.CHEST.defaultBlockState());
            target=new Husk(EntityType.HUSK,p.serverLevel());target.moveTo(0,-59,8,0,0);target.setNoAi(true);target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);target.setHealth(1024);p.serverLevel().addFreshEntity(target);
            DomainConfig.LIMITLESS_TERRAIN.set(false);LimitlessService.reset(p);
        });
        if(ticks==20)key(true);
        if(ticks==24)server(mc,p->check(state(p).phase()==MaximumBlue.PREPARING,"initial press uses neutral setup"));
        if(ticks==45)server(mc,p->{check(state(p).phase()==MaximumBlue.CHARGING,"held key charges instead of launching ordinary Blue");double distance=state(p).position().distanceTo(p.getEyePosition());check(distance>2&&distance<2.5,"charge orb stays beyond hand instead of near camera");});
        if(ticks==65){check(maximumVoices==1&&ordinaryVoices==0,"selected extracted voice plays once without ordinary voice");Screenshot.grab(mc.gameDirectory,"maximum-blue-charge.png",mc.getMainRenderTarget(),c->{});}
        if(ticks==135)server(mc,p->{check(state(p).phase()==MaximumBlue.ACTIVE,"full charge stays controllable while held");first=state(p).position();check(target.getHealth()<1024,"maximum core inflicts real damage");check(p.serverLevel().getBlockState(WALL).is(Blocks.STONE_BRICKS),"terrain toggle off preserves building");DomainConfig.LIMITLESS_TERRAIN.set(true);});
        if(ticks==125)server(mc,p->check(state(p).position().distanceTo(p.getEyePosition())<10,"core unfolds forward without jumping to full range"));
        if(ticks==170)check(releaseVoices==1,"confirmed Ao shout dispatched once when core becomes active");
        if(ticks==175)server(mc,p->{check(p.serverLevel().getBlockState(WALL).isAir(),"enabled maximum Blue carves building");check(p.serverLevel().getBlockState(BEDROCK).is(Blocks.BEDROCK),"bedrock preserved");check(p.serverLevel().getBlockState(CHEST).is(Blocks.CHEST),"container preserved");check(!p.serverLevel().getBlockState(new BlockPos(0,-61,0)).isAir(),"caster footing preserved");check(p.serverLevel().getBlockState(new BlockPos(17,-59,10)).is(Blocks.STONE_BRICKS),"outside radius preserved");});
        if(ticks>=180&&ticks<=235){mc.player.setYRot((ticks-180)*-2f);mc.player.setXRot(0);}
        if(ticks>=20&&ticks<=270&&ticks%2==0)Screenshot.grab(mc.gameDirectory,String.format(java.util.Locale.ROOT,"maximum-blue-%04d.png",(ticks-20)/2),mc.getMainRenderTarget(),c->{});
        if(ticks==230){check(LimitlessRenderer.ready()&&LimitlessRenderer.quads()>0,"native maximum sphere renders");Screenshot.grab(mc.gameDirectory,"maximum-blue-sweep.png",mc.getMainRenderTarget(),c->{});server(mc,p->{check(state(p).position().distanceTo(first)>8,"server orb follows swept crosshair");check(state(p).position().distanceTo(p.getEyePosition())<MaximumBlue.DISTANCE+2,"controlled orb remains near caster");});}
        if(ticks==250)key(false);
        if(ticks==257)server(mc,p->check(state(p).phase()==MaximumBlue.FADING,"release enters visual fade"));
        if(ticks==275)server(mc,p->{check(LimitlessService.snapshot(p).isEmpty(),"release removes cast and pending terrain");LimitlessService.reset(p);});
        if(ticks==285)key(true);
        if(ticks==288)key(false);
        if(ticks==295)server(mc,p->check(state(p).phase()==0&&state(p).charge()==16,"quick tap falls back to ordinary Blue"));
        if(ticks==315)server(mc,p->{check(!MaximumBlue.phase(state(p).phase()),"ordinary Blue still launches");LimitlessService.nullify(p.getUUID());LimitlessService.reset(p);LimitlessService.beginBlueHold(p);});
        if(ticks==330)server(mc,p->{LimitlessService.nullify(p.getUUID());check(LimitlessService.snapshot(p).isEmpty(),"nullification cleans up held maximum charge");});
        if(ticks==345){check(maximumVoices==2&&ordinaryVoices==1,"quick tap and new held cast each select correct voice");LogUtils.getLogger().info("MAXIMUM_BLUE_TEST_COMPLETE checks={}",checks);mc.stop();}
    }
}
