package dev.unlimitedvoid.server;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.MahoragaEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;

public final class PlayerSummonService {
    public static int cooldown(ServerPlayer p){return (int)Math.max(0,Math.min(1200,p.getPersistentData().getLong("uv_player_mahoraga_ready")-p.level().getGameTime()));}
    public static boolean summon(ServerPlayer p){
        if(!TechniqueLoadoutService.sukuna(p)||!TechniqueLoadoutService.passives(p)||!ProgressionService.unlocked(p,SukunaProgression.MAHORAGA)||TechniqueLoadoutService.busy(p)||cooldown(p)>0)return false;
        if(p.getPersistentData().hasUUID("uv_player_mahoraga")&&p.serverLevel().getEntity(p.getPersistentData().getUUID("uv_player_mahoraga")) instanceof MahoragaEntity living&&living.isAlive())return false;
        if(p.serverLevel().getEntitiesOfClass(MahoragaEntity.class,p.getBoundingBox().inflate(128),m->m.ownerId().isPresent()).size()>=8)return false;
        var m=DomainEntities.MAHORAGA.get().create(p.serverLevel());if(m==null)return false;
        Vec3 forward=p.getLookAngle().multiply(1,0,1).normalize();if(forward.lengthSqr()<.5)forward=new Vec3(0,0,1);Vec3 side=new Vec3(forward.z,0,-forward.x);
        for(double r:new double[]{4,7,12})for(Vec3 dir:new Vec3[]{forward,side,side.scale(-1),forward.scale(-1)}){
            Vec3 point=p.position().add(dir.scale(r));if(!p.serverLevel().hasChunkAt(BlockPos.containing(point)))continue;
            var ground=ShrinePlacement.center(p.serverLevel(),point.add(0,1,0));if(ground.isEmpty())continue;Vec3 feet=ground.get().add(0,-1,0);m.moveTo(feet.x,feet.y,feet.z,p.getYRot(),0);
            if(!p.serverLevel().noCollision(m,m.getBoundingBox())||!p.serverLevel().getFluidState(m.blockPosition()).isEmpty())continue;
            if(!ProgressionService.spendSupport(p,60))return false;
            m.bind(p);if(!p.serverLevel().addFreshEntity(m))return false;
            p.getPersistentData().putUUID("uv_player_mahoraga",m.getUUID());p.getPersistentData().putLong("uv_player_mahoraga_ready",p.level().getGameTime()+1200);
            p.serverLevel().playSound(null, p, DomainSounds.MAHORAGA_PLAYER_SUMMON.get(),
                    SoundSource.PLAYERS, DomainSounds.gain(1.0f), 1.0f);
            TechniqueLoadoutService.sync(p);return true;
        }return false;
    }
    private PlayerSummonService(){}
}
