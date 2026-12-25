package com.forsakenmagic.client;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * The Rapier of the Strix hooks are only looks, so a hook that finds no place to go is left out instead of stopping the
 * game. This says so in the log.
 */
public final class RapierMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("forsakenmagic");

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        boolean arm = mixinClassName.endsWith("RapierArmMixin");
        if (!isCalled(targetClass, arm ? "forsakenmagic$rapierArm" : "forsakenmagic$rapierBlade")) {
            LOG.warn("The Rapier of the Strix {} hook did not apply to {}. The rapier still works, but its {} is off.",
                    arm ? "arm" : "blade", targetClassName, arm ? "guard and thrust pose" : "blade alignment");
        }
    }

    /** Mixin renames a hook's method but keeps its own name at the end, and only a hook that applied is called. */
    static boolean isCalled(ClassNode target, String hook) {
        for (MethodNode method : target.methods) {
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.name.endsWith(hook)) {
                    return true;
                }
            }
        }
        return false;
    }
}
