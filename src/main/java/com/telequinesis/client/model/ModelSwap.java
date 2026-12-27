package com.telequinesis.client.model;

import com.telequinesis.Telequinesis;
import com.telequinesis.client.render.EnergyLayer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * Cambia el modelo dentro del render normal del jugador, en vez de reemplazar el render completo.
 * Así siguen funcionando la capa, los élitros y lo que agreguen otros mods.
 */
public final class ModelSwap {
    private ModelSwap() {}

    public static void install(PlayerRenderer renderer, boolean slim, EntityModelSet models) {
        try {
            // Se buscan por tipo y no por nombre: el nombre interno cambia entre desarrollo y juego normal.
            Field model = fieldOfType(EntityModel.class);
            Field layers = fieldOfType(List.class);
            model.set(renderer, new PsiPlayerModel(models.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim));

            @SuppressWarnings("unchecked")
            List<Object> list = (List<Object>) layers.get(renderer);
            HumanoidArmorLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>, BendArmorModel<AbstractClientPlayer>> armor = new HumanoidArmorLayer<>(renderer,
                    new BendArmorModel<>(models.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_INNER_ARMOR : ModelLayers.PLAYER_INNER_ARMOR), 0.5f),
                    new BendArmorModel<>(models.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_OUTER_ARMOR : ModelLayers.PLAYER_OUTER_ARMOR), 1.0f),
                    Minecraft.getInstance().getModelManager());
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getClass() == HumanoidArmorLayer.class) {
                    list.set(i, armor);
                    break;
                }
            }
            renderer.addLayer(new EnergyLayer<>(renderer));
        } catch (ReflectiveOperationException | RuntimeException e) {
            Telequinesis.LOG.error("No se pudo instalar el modelo animado; el jugador usara el modelo normal", e);
        }
    }

    private static Field fieldOfType(Class<?> type) throws NoSuchFieldException {
        for (Field f : LivingEntityRenderer.class.getDeclaredFields()) {
            if (f.getType() == type && !Modifier.isStatic(f.getModifiers())) {
                f.setAccessible(true);
                return f;
            }
        }
        throw new NoSuchFieldException("LivingEntityRenderer: " + type.getSimpleName());
    }
}
