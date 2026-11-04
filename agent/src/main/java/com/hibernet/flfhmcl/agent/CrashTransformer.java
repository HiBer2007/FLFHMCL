package com.hibernet.flfhmcl.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

/// 对 HMCL 的崩溃入口与设置初始化做兼容改写：
/// - CrashReporter.uncaughtException 优先交给 FLFHMCL CrashBridge；
/// - SettingsManager.init 在已加载时直接返回，允许 FLFHMCL 预初始化。
final class CrashTransformer implements ClassFileTransformer {

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (className == null) return null;
        if (className.startsWith("org/jackhuang/hmcl/setting/SettingsManager")
                || className.equals("org/jackhuang/hmcl/util/CrashReporter")) {
            System.err.println("[FLF] CrashTransformer sees " + className);
        }
        if (className.equals("org/jackhuang/hmcl/util/CrashReporter")) {
            return patchCrashReporter(classfileBuffer);
        }
        if (className.equals("org/jackhuang/hmcl/setting/SettingsManager")) {
            return patchSettingsManager(classfileBuffer);
        }
        return null;
    }

    private byte[] patchCrashReporter(byte[] original) {
        try {
            ClassReader reader = new ClassReader(original);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            for (MethodNode method : node.methods) {
                if (!"uncaughtException".equals(method.name)
                        || !"(Ljava/lang/Thread;Ljava/lang/Throwable;)V".equals(method.desc)) {
                    continue;
                }
                LabelNode proceed = new LabelNode();
                InsnList hook = new InsnList();
                hook.add(new org.objectweb.asm.tree.VarInsnNode(Opcodes.ALOAD, 1));
                hook.add(new org.objectweb.asm.tree.VarInsnNode(Opcodes.ALOAD, 2));
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "com/hibernet/flfhmcl/crash/CrashBridge", "handle",
                        "(Ljava/lang/Thread;Ljava/lang/Throwable;)Z", false));
                hook.add(new JumpInsnNode(Opcodes.IFEQ, proceed));
                hook.add(new InsnNode(Opcodes.RETURN));
                hook.add(proceed);
                method.instructions.insert(hook);
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                return writer.toByteArray();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private byte[] patchSettingsManager(byte[] original) {
        try {
            ClassReader reader = new ClassReader(original);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            for (MethodNode method : node.methods) {
                if (!"init".equals(method.name) || !"()V".equals(method.desc)) {
                    continue;
                }
                LabelNode proceed = new LabelNode();
                InsnList hook = new InsnList();
                hook.add(new FieldInsnNode(Opcodes.GETSTATIC,
                        "org/jackhuang/hmcl/setting/SettingsManager", "launcherSettings",
                        "Lorg/jackhuang/hmcl/setting/LauncherSettings;"));
                hook.add(new JumpInsnNode(Opcodes.IFNULL, proceed));
                hook.add(new InsnNode(Opcodes.RETURN));
                hook.add(proceed);
                method.instructions.insert(hook);
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                return writer.toByteArray();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
