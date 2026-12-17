package com.cosmos.enchants.mixin;

import com.cosmos.enchants.ModInfo;
import com.cosmos.enchants.xp.CrimsonOrbs;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ExperienceOrbRenderer;
import net.minecraft.client.renderer.entity.state.ExperienceOrbRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ExperienceOrb;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

@Mixin(ExperienceOrbRenderer.class)
public abstract class ExperienceOrbRendererMixin {
    @Shadow
    @Final
    private static RenderType RENDER_TYPE;

    @Unique
    private static final Set<ExperienceOrbRenderState> cosmosench$crimsonStates =
            Collections.newSetFromMap(new WeakHashMap<>());

    @Unique
    private static final ThreadLocal<Boolean> cosmosench$redSubmit = ThreadLocal.withInitial(() -> false);

    @Unique
    private static RenderType cosmosench$redRenderType;

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/ExperienceOrb;Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;F)V",
            at = @At("RETURN")
    )
    private void cosmosench$markCrimsonOrb(ExperienceOrb entity, ExperienceOrbRenderState state, float partial, CallbackInfo ci) {
        Component name = entity.getCustomName();
        if (name != null && CrimsonOrbs.MARKER_NAME.equals(name.getString())) {
            cosmosench$crimsonStates.add(state);
        } else {
            cosmosench$crimsonStates.remove(state);
        }
    }

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD")
    )
    private void cosmosench$beginSubmit(ExperienceOrbRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        cosmosench$redSubmit.set(cosmosench$crimsonStates.contains(state));
    }

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("RETURN")
    )
    private void cosmosench$endSubmit(ExperienceOrbRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        cosmosench$redSubmit.set(false);
    }

    @Redirect(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/renderer/entity/ExperienceOrbRenderer;RENDER_TYPE:Lnet/minecraft/client/renderer/rendertype/RenderType;",
                    opcode = Opcodes.GETSTATIC
            )
    )
    private RenderType cosmosench$chooseRenderType() {
        if (Boolean.TRUE.equals(cosmosench$redSubmit.get())) {
            if (cosmosench$redRenderType == null) {
                cosmosench$redRenderType = RenderTypes.entityTranslucent(ModInfo.id("textures/entity/crimson_orb.png"));
            }
            return cosmosench$redRenderType;
        }
        return RENDER_TYPE;
    }
}
