package dev.unlimitedvoid.client;
import dev.unlimitedvoid.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
/** Keep event registration independent of the renderer superclass initialization. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class NpcClientRegistration {
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event){event.registerLayerDefinition(MahoragaModel.LAYER,MahoragaModel::layer);}
    @SubscribeEvent public static void registerNpcRenderers(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(DomainEntities.INNOCENT_SUN_DOG.get(),InnocentSunDogRenderer::new);
        event.registerEntityRenderer(DomainEntities.SUN_DOG_SERVANT.get(),InnocentSunDogRenderer::new);
        event.registerEntityRenderer(DomainEntities.STATION_CURSE.get(), net.minecraft.client.renderer.entity.HuskRenderer::new);
        event.registerEntityRenderer(DomainEntities.MAHORAGA.get(),MahoragaRenderer::new);event.registerEntityRenderer(DomainEntities.TOJI.get(),TojiRenderer::new);event.registerEntityRenderer(DomainEntities.RAMPAGING_TOJI.get(),TojiRenderer::new);
        com.mojang.logging.LogUtils.getLogger().info("NPC renderers registering");
        event.registerEntityRenderer(DomainEntities.AWAKENED_GOJO.get(),c->new JujutsuNpcRenderer(c,true));
        event.registerEntityRenderer(DomainEntities.STUDENT_GOJO.get(),c->new JujutsuNpcRenderer(c,true));
        event.registerEntityRenderer(DomainEntities.SUKUNA_16.get(),c->new JujutsuNpcRenderer(c,false));
        event.registerEntityRenderer(DomainEntities.SHINJUKU_GOJO.get(),c->new JujutsuNpcRenderer(c,true));
        event.registerEntityRenderer(DomainEntities.MEGUMI_SUKUNA.get(),c->new JujutsuNpcRenderer(c,false));
        event.registerEntityRenderer(DomainEntities.TRUE_SUKUNA.get(),c->new JujutsuNpcRenderer(c,false));
    }
}
