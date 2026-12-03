package dev.unlimitedvoid.server;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.MahoragaEntity;
import dev.unlimitedvoid.network.TechniqueLoadoutNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID)
public final class TechniqueLoadoutService {
    public static final String FAMILY="uv_technique_family";
    public static TechniqueForm form(ServerPlayer p) {
        return p.getPersistentData().contains(FAMILY)
                ? TechniqueForm.fromSavedId(p.getPersistentData().getInt(FAMILY)) : TechniqueForm.SELF;
    }
    public static boolean gojo(ServerPlayer p){return form(p)==TechniqueForm.GOJO;}
    public static boolean sukuna(ServerPlayer p){return form(p)==TechniqueForm.SUKUNA;}
    public static int activePath(ServerPlayer p){return gojo(p)?1:sukuna(p)?2:0;}
    public static boolean busy(ServerPlayer p){return LimitlessService.hasActive(p.getUUID())||FugaService.casting(p.getUUID())||PlayerSlashService.casting(p)||WorldSlashService.preparing(p)||DomainService.ownsDomain(p)||BindingVowService.preparing(p)||DomainService.isCaptive(p.getUUID());}
    public static boolean change(ServerPlayer p, TechniqueForm next) {
        TechniqueForm current = form(p);
        if (current == next) return false;
        if (current != TechniqueForm.SELF && next != TechniqueForm.SELF) {
            p.displayClientMessage(Component.translatable("message.unlimitedvoid.form_return_first"), true);
            return false;
        }
        long now = p.level().getGameTime();
        if (!p.isAlive() || p.isSpectator() || busy(p) || now < p.getPersistentData().getLong("uv_family_ready")) {
            p.displayClientMessage(Component.translatable("message.unlimitedvoid.form_busy"), true);
            return false;
        }
        p.getPersistentData().putInt(FAMILY, next.ordinal());
        if (next != TechniqueForm.SELF) p.getPersistentData().putLong("uv_family_ready", now + 30);
        if (current == TechniqueForm.SUKUNA) dismissSummon(p);
        p.getPersistentData().putLong("uv_form_started", p.level().getGameTime());
        if (current == TechniqueForm.SUKUNA || next == TechniqueForm.SUKUNA) {
            p.getPersistentData().putLong("uv_sukuna_marks_started", now);
            TechniqueLoadoutNetwork.form(p);
        }
        if (next != TechniqueForm.SELF) playTransformationVoice(p, next);
        selectDomain(p);
        sync(p);
        return true;
    }
    private static boolean gojoUnlocked(ServerPlayer p, int level) {
        return ProgressionService.unrestricted(p) || ProgressionService.data(p).getInt("Path")==1
                && ProgressionRules.level(ProgressionService.xp(p))>=level;
    }
    public static boolean passives(ServerPlayer p){int path=activePath(p);return path!=0&&p.isAlive()&&!p.isSpectator()&&!BindingVowService.blocked(p)&&!CursedToolCombat.nullified(p)&&!CombatArtsService.amplification(p)&&(path==1?gojoUnlocked(p,1):ProgressionService.unlocked(p,SukunaProgression.DISMANTLE));}
    public static boolean reverseUnlocked(ServerPlayer p) {
        return gojo(p) ? gojoUnlocked(p,4) : sukuna(p) && ProgressionService.unlocked(p,SukunaProgression.REVERSE);
    }
    public static float cost(ServerPlayer p,float amount){return gojo(p)&&passives(p)?amount*.5f:amount;}
    private static void selectDomain(ServerPlayer p) {
        if (form(p) != TechniqueForm.SELF)
            DomainService.selectLoadout(p, gojo(p) ? DomainKind.VOID : DomainKind.SHRINE);
    }
    public static void domain(ServerPlayer p){if(form(p)==TechniqueForm.SELF)return;selectDomain(p);DomainService.toggle(p);}
    public static void skill(ServerPlayer p,int slot,boolean alternate){if(!sukuna(p))return;if(slot==2){if(alternate){
        if(!ProgressionService.unlocked(p,SukunaProgression.MAHORAGA))
            p.displayClientMessage(ProgressionService.fingerRequirement(SukunaProgression.MAHORAGA),true);
        else if(!PlayerSummonService.summon(p))p.displayClientMessage(Component.literal("魔虚罗暂不可召唤：需要60咒力、空旷地面，且召唤不在冷却中。"),true);
    }else FugaService.request(p);}else PlayerSlashService.request(p,slot==1);}
    public static int passiveFlags(ServerPlayer p){
        if(!passives(p))return 0;
        int innate = gojo(p) ? 2+(DomainConfig.GOJO_INFINITY.get()?1:0)
                : ProgressionService.unlocked(p,SukunaProgression.REINFORCEMENT)?8:0;
        return innate+(reverseUnlocked(p)?4:0);
    }
    public static void sync(ServerPlayer p){TechniqueLoadoutNetwork.sync(p,form(p),PlayerSlashService.cooldown(p,false),PlayerSlashService.cooldown(p,true),PlayerSummonService.cooldown(p),passiveFlags(p));}
    public static void dismissSummon(ServerPlayer p){if(p.getPersistentData().hasUUID("uv_player_mahoraga")&&p.serverLevel().getEntity(p.getPersistentData().getUUID("uv_player_mahoraga")) instanceof MahoragaEntity m)m.dismiss();}
    public static void syncSelf(ServerPlayer p) {
        sync(p);
        WorldSlashService.sync(p);
        TechniqueLoadoutNetwork.formTo(p, p);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p){selectDomain(p);syncSelf(p);}}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){for(String key:new String[]{FAMILY,"uv_form_started","uv_sukuna_marks_started","uv_family_ready","uv_player_mahoraga_ready","uv_player_slash_z","uv_player_slash_x"})if(e.getOriginal().getPersistentData().contains(key))e.getEntity().getPersistentData().put(key,e.getOriginal().getPersistentData().get(key).copy());}
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p){selectDomain(p);syncSelf(p);}}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;if(p.tickCount%20==0)sync(p);if(form(p)==TechniqueForm.SELF)return;long age=p.level().getGameTime()-p.getPersistentData().getLong("uv_form_started");if(age>=0&&age<30&&p.getPersistentData().contains("uv_form_started")&&p.tickCount%3==0){boolean blue=gojo(p);var dust=new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(blue?.15f:.34f,blue?.65f:.015f,blue?1:.045f),.7f);double a=age*.35;for(int i=0;i<6;i++){double t=a+i*Math.PI/3;p.serverLevel().sendParticles(dust,p.getX()+Math.cos(t)*.65,p.getY()+.2+i*.28,p.getZ()+Math.sin(t)*.65,1,.02,.06,.02,.01);}}}
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking e){if(e.getEntity() instanceof ServerPlayer viewer&&e.getTarget() instanceof ServerPlayer owner)TechniqueLoadoutNetwork.formTo(viewer,owner);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)dismissSummon(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)syncSelf(p);}
    private static void playTransformationVoice(ServerPlayer speaker, TechniqueForm form) {
        var voice = form == TechniqueForm.GOJO ? DomainSounds.GOJO_TRANSFORM_VOICE : DomainSounds.SUKUNA_TRANSFORM_VOICE;
        speaker.serverLevel().playSound(null, speaker, voice.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, DomainSounds.gain(1.0f), 1.0f);
    }

    private TechniqueLoadoutService(){}
}
