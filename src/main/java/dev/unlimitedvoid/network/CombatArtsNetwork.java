package dev.unlimitedvoid.network;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.server.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

public final class CombatArtsNetwork {
    private static final String VERSION="4";
    private static final net.minecraftforge.network.simple.SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation(UnlimitedVoid.ID,"combat_arts"),()->VERSION,VERSION::equals,VERSION::equals);
    private record Flash(int target,net.minecraft.world.phys.Vec3 contact,net.minecraft.world.phys.Vec3 direction,long seed,int stage){}
    private record Art(int operation){}
    private record Arena(int operation,int red,int blue,int redCount,int blueCount,boolean terrain){}
    private record Status(String text){}
    private record ArenaMusic(boolean active){}
    private record VowStatus(int kind,int prepare,int window,int burnout,int cooldown){}
    private static boolean ready(ServerPlayer p){long now=p.level().getGameTime();if(!p.isAlive()||p.isSpectator()||now-p.getPersistentData().getLong("uv_arts_request")<5)return false;p.getPersistentData().putLong("uv_arts_request",now);return true;}
    private static void vector(net.minecraft.network.FriendlyByteBuf b,net.minecraft.world.phys.Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static net.minecraft.world.phys.Vec3 vector(net.minecraft.network.FriendlyByteBuf b){return new net.minecraft.world.phys.Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    public static void register(){
        CHANNEL.messageBuilder(ArenaMusic.class,5,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m,b)->b.writeBoolean(m.active()))
                .decoder(b->new ArenaMusic(b.readBoolean()))
                .consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        ()->()->dev.unlimitedvoid.client.ShinjukuMusic.battle(m.active()))).add();
        CHANNEL.messageBuilder(Flash.class,3,NetworkDirection.PLAY_TO_CLIENT).encoder((m,b)->{b.writeVarInt(m.target);vector(b,m.contact);vector(b,m.direction);b.writeLong(m.seed);b.writeVarInt(m.stage);}).decoder(b->{int id=b.readVarInt();var p=vector(b);var d=vector(b);long seed=b.readLong();int stage=b.readVarInt();if(id<0||!Double.isFinite(p.lengthSqr())||Math.abs(p.x)>30000001||Math.abs(p.z)>30000001||Math.abs(p.y)>100000||!Double.isFinite(d.lengthSqr())||d.lengthSqr()<.9||d.lengthSqr()>1.1||stage<1||stage>4)throw new IllegalArgumentException("Invalid Black Flash");return new Flash(id,p,d,seed,stage);}).consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->dev.unlimitedvoid.client.BlackFlashRenderer.receive(m.target,m.contact,m.direction,m.seed,m.stage))).add();
        CHANNEL.messageBuilder(Art.class,0,NetworkDirection.PLAY_TO_SERVER).encoder((m,b)->b.writeVarInt(m.operation)).decoder(b->{int op=b.readVarInt();if(op<0||op>6)throw new IllegalArgumentException("Invalid art");return new Art(op);}).consumerMainThread((m,c)->{var p=c.get().getSender();if(p==null||!ready(p))return;
            if(m.operation>=2){if(m.operation==5)BindingVowService.cancel(p);else if(m.operation!=6&&!BindingVowService.arm(p,m.operation-1))p.displayClientMessage(net.minecraft.network.chat.Component.literal("无法订立：检查束缚冷却、施法状态及剩余咒力（孤注一掷至少30）。"),true);BindingVowService.sync(p);return;}
            boolean success;
            if(m.operation==0){if(CombatArtsService.amplification(p)){CombatArtsService.stopAmplification(p);success=true;}else success=CombatArtsService.amplify(p);}
            else if(p.hasEffect(CursedToolEffects.SIMPLE_DOMAIN.get())){CombatArtsService.stopSimple(p);success=true;}else success=CombatArtsService.simple(p);
            if(!success){long cooldown=p.getPersistentData().getLong(m.operation==0?"uv_amp_ready":"uv_simple_ready")-p.level().getGameTime();p.displayClientMessage(cooldown>0?net.minecraft.network.chat.Component.translatable("message.unlimitedvoid.arts_cooldown",(cooldown+19)/20):net.minecraft.network.chat.Component.translatable("message.unlimitedvoid.arts_unavailable"),true);}
        }).add();
        CHANNEL.messageBuilder(Arena.class,1,NetworkDirection.PLAY_TO_SERVER).encoder((m,b)->{b.writeVarInt(m.operation);b.writeVarInt(m.red);b.writeVarInt(m.blue);b.writeVarInt(m.redCount);b.writeVarInt(m.blueCount);b.writeBoolean(m.terrain);})
            .decoder(b->{int op=b.readVarInt(),r=b.readVarInt(),bl=b.readVarInt(),rc=b.readVarInt(),bc=b.readVarInt();boolean terrain=b.readBoolean();if(op<0||op>2||r<0||r>8||bl<0||bl>8||rc<1||rc>6||bc<1||bc>6)throw new IllegalArgumentException("Invalid arena options");return new Arena(op,r,bl,rc,bc,terrain);})
            .consumerMainThread((m,c)->{var p=c.get().getSender();if(p==null||!ready(p))return;if(m.operation==0)ArenaService.start(p,m.red,m.blue,m.redCount,m.blueCount,m.terrain);else if(m.operation==1)ArenaService.clear(p);else ArenaService.status(p);}).add();
        CHANNEL.messageBuilder(Status.class,2,NetworkDirection.PLAY_TO_CLIENT).encoder((m,b)->b.writeUtf(m.text,2048)).decoder(b->new Status(b.readUtf(2048))).consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->dev.unlimitedvoid.client.ArenaSetupScreen.receive(m.text))).add();
        CHANNEL.messageBuilder(VowStatus.class,4,NetworkDirection.PLAY_TO_CLIENT).encoder((m,b)->{b.writeVarInt(m.kind);b.writeVarInt(m.prepare);b.writeVarInt(m.window);b.writeVarInt(m.burnout);b.writeVarInt(m.cooldown);}).decoder(b->{int k=b.readVarInt(),p=b.readVarInt(),w=b.readVarInt(),burn=b.readVarInt(),cd=b.readVarInt();if(k<0||k>3||p<0||p>40||w<0||w>240||burn<0||burn>dev.unlimitedvoid.WorldSlashRules.BURNOUT||cd<0||cd>600)throw new IllegalArgumentException("Invalid vow state");return new VowStatus(k,p,w,burn,cd);}).consumerMainThread((m,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->dev.unlimitedvoid.client.BindingVowScreen.receive(m.kind,m.prepare,m.window,m.burnout,m.cooldown))).add();
    }
    public static void flash(net.minecraft.world.entity.LivingEntity target,net.minecraft.world.phys.Vec3 contact,net.minecraft.world.phys.Vec3 direction,long seed,int stage){CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->target),new Flash(target.getId(),contact,direction,seed,stage));}
    public static void art(int operation){CHANNEL.sendToServer(new Art(operation));}
    public static void vowStatus(ServerPlayer p,int kind,int prepare,int window,int burnout,int cooldown){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new VowStatus(kind,prepare,window,burnout,cooldown));}
    public static void arena(int operation,int red,int blue,int redCount,int blueCount,boolean terrain){CHANNEL.sendToServer(new Arena(operation,red,blue,redCount,blueCount,terrain));}
    public static void arenaMusic(ServerPlayer p,boolean active){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new ArenaMusic(active));}
    public static void arenaStatus(ServerPlayer p,String text){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Status(text.length()>2048?text.substring(0,2048):text));}
}
