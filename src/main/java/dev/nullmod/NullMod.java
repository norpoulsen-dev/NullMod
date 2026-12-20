package dev.nullmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

public class NullMod implements ModInitializer {
    public static final String MOD_ID = "nullmod";

    @Override
    public void onInitialize() {
        ModItems.init();

        PayloadTypeRegistry.playC2S().register(NullActionPayload.ID, NullActionPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(NullActionPayload.ID,
                (payload, context) -> NullManager.queue(context.player().getUuid(), payload.action()));

        ServerTickEvents.END_SERVER_TICK.register(NullManager::tick);

        // Null players never hurt their owner while the owner carries the totem
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            Entity attacker = source.getAttacker();
            if (attacker != null && entity instanceof PlayerEntity player
                    && NullManager.isOwnedBy(attacker, player)
                    && NullManager.hasTotem(player)) {
                return false;
            }
            return true;
        });
    }
}
