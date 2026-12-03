package dev.unlimitedvoid.server;
import dev.unlimitedvoid.*;
import dev.unlimitedvoid.network.ProgressionNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID)
public final class ProgressionService {
    private static final Map<UUID,Long> REQUESTS=new HashMap<>();
    public static CompoundTag data(ServerPlayer p){
        var root=p.getPersistentData();if(!root.contains("uv_progression",10)){var d=new CompoundTag();d.putFloat("Energy",100);root.put("uv_progression",d);}return root.getCompound("uv_progression");
    }
    public static int xp(ServerPlayer p){return Math.max(0,Math.min(100000,data(p).getInt("Xp")));}
    public static int fingers(ServerPlayer player) {
        var progress = data(player);
        if (!progress.contains("SukunaFingers") && progress.getInt("Path") == 2) progress.putInt("SukunaFingers", 1);
        return SukunaProgression.clamp(progress.getInt("SukunaFingers"));
    }
    public static boolean unrestricted(ServerPlayer player) {
        return !DomainConfig.SURVIVAL_PROGRESSION.get() || player.getAbilities().instabuild;
    }
    public static boolean unlocked(ServerPlayer player, SukunaProgression ability) {
        return unrestricted(player) || ability.unlocked(fingers(player));
    }
    public static Component fingerRequirement(SukunaProgression ability) {
        return Component.translatable("message.unlimitedvoid.fingers_required",
                Component.translatable(ability.translation()), ability.fingers());
    }
    public static boolean swallowFinger(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return false;
        int count = fingers(player);
        if (count >= SukunaProgression.MAX_FINGERS) return false;
        int next = count + 1;
        data(player).putInt("SukunaFingers", next);
        var message = Component.translatable("message.unlimitedvoid.fingers_count", next, SukunaProgression.MAX_FINGERS);
        for (var ability : SukunaProgression.values()) {
            if (ability.fingers() == next)
                message.append(" · ").append(Component.translatable("message.unlimitedvoid.fingers_unlock",
                        Component.translatable(ability.translation())));
        }
        player.displayClientMessage(message, true);
        TechniqueLoadoutService.sync(player);
        sync(player, false);
        return true;
    }
    public static boolean spend(ServerPlayer p,int ability){
        if(BindingVowService.blocked(p))return false;
        if(!DomainConfig.SURVIVAL_PROGRESSION.get()||p.getAbilities().instabuild)return true;
        var d=data(p);int path=d.getInt("Path"),xp=xp(p);float energy=d.getFloat("Energy");
        if(!ProgressionRules.unlocked(path,xp,fingers(p),ability)){
            var fingerAbility = ProgressionRules.fingerAbility(ability);
            p.displayClientMessage(fingerAbility != null ? fingerRequirement(fingerAbility) :
                    Component.literal(path!=1?"潜行持眼罩右键，觉醒五条术式":"需要熟练等级 "+ProgressionRules.required(ability)),true);
            sync(p,false);return false;
        }
        float cost=BindingVowService.allInArmed(p)&&ability<4?0:TechniqueLoadoutService.cost(p,BlackFlashRules.cost(ProgressionRules.cost(ability),BlackFlashRules.stage(p)));
        if(!Float.isFinite(energy)||energy<cost){p.displayClientMessage(Component.literal("咒力不足，稍作休息恢复"),true);return false;}
        d.putFloat("Energy",Math.max(0,energy-cost));d.putInt("Xp",Math.min(100000,xp+2));
        d.putInt("Mastery_"+ability,Math.min(10000,d.getInt("Mastery_"+ability)+1));sync(p,false);return true;
    }
    public static boolean spendSupport(ServerPlayer p,float cost){
        if(!DomainConfig.SURVIVAL_PROGRESSION.get()||p.getAbilities().instabuild)return true;
        cost=TechniqueLoadoutService.cost(p,BlackFlashRules.cost(cost,BlackFlashRules.stage(p)));
        var d=data(p);float value=d.getFloat("Energy");if(!Float.isFinite(value)||value<cost){p.displayClientMessage(Component.translatable("message.unlimitedvoid.arts_no_energy"),true);return false;}
        d.putFloat("Energy",value-cost);sync(p,false);return true;
    }
    static boolean spendExact(ServerPlayer player, float cost) {
        if (unrestricted(player)) return true;
        float energy = BindingVowService.energy(player);
        if (energy + .0001f < cost) return false;
        data(player).putFloat("Energy", Math.max(0, energy - cost));
        sync(player, false);
        return true;
    }
    @SubscribeEvent public static void choose(PlayerInteractEvent.RightClickItem event){
        if(event.getHand()!=InteractionHand.MAIN_HAND||!(event.getEntity() instanceof ServerPlayer p)||!p.isShiftKeyDown()||!DomainConfig.SURVIVAL_PROGRESSION.get())return;
        var stack=p.getMainHandItem();if(!stack.is(DomainItems.BLINDFOLD.get()))return;
        event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
        var d=data(p);if(d.getInt("Path")!=1){
            fingers(p); // Migrate a legacy Sukuna path before replacing the old route marker.
            d.putInt("Path",1);d.putFloat("Energy",ProgressionRules.maximum(xp(p)));if(!p.getAbilities().instabuild)stack.shrink(1);
            TechniqueLoadoutService.sync(p);
            p.displayClientMessage(Component.literal("已觉醒五条路线：苍已解锁"),false);}
        else p.displayClientMessage(Component.literal("已觉醒五条术式，继续练习和击败怪物提升熟练度"),true);sync(p,true);
    }
    @SubscribeEvent public static void kill(LivingDeathEvent event){if(event.getEntity() instanceof Enemy&&!(event.getEntity() instanceof dev.unlimitedvoid.entity.StationCurse)&&event.getSource().getEntity() instanceof ServerPlayer p&&DomainConfig.SURVIVAL_PROGRESSION.get()&&!p.getAbilities().instabuild){data(p).putInt("Xp",Math.min(100000,xp(p)+12));sync(p,false);}}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.player instanceof ServerPlayer p)||p.tickCount%20!=0)return;
        var d=data(p);float energy=d.getFloat("Energy");d.putFloat("Energy",Math.min(ProgressionRules.maximum(xp(p)),Float.isFinite(energy)?Math.max(0,energy)+(BindingVowService.burnout(p)>0?0:BlackFlashRules.regeneration(BlackFlashRules.stage(p))):0));sync(p,false);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){
        for(String key:new String[]{"uv_progression","uv_arena"})if(event.getOriginal().getPersistentData().contains(key))event.getEntity().getPersistentData().put(key,event.getOriginal().getPersistentData().get(key).copy());
    }
    public static void request(ServerPlayer p,boolean open){long now=p.serverLevel().getGameTime();if(now-REQUESTS.getOrDefault(p.getUUID(),-100L)<10)return;REQUESTS.put(p.getUUID(),now);sync(p,open);}
    public static void sync(ServerPlayer p,boolean open){var d=data(p);float energy=d.getFloat("Energy");ProgressionNetwork.send(p,new ProgressionNetwork.State(DomainConfig.SURVIVAL_PROGRESSION.get(),p.getAbilities().instabuild,Math.max(0,Math.min(2,d.getInt("Path"))),xp(p),fingers(p),Math.max(0,Math.min(ProgressionRules.maximum(xp(p)),Float.isFinite(energy)?energy:0)),DomainService.cooldown(p),open));}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){REQUESTS.remove(event.getEntity().getUUID());}
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppingEvent event){REQUESTS.clear();}
}
