package dev.hope.obf;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

import java.util.Random;

/**
 * Шифрование строковых констант в теле методов.
 *
 * Каждая строка в коде заменяется на зашифрованную + вызов инъецированного декриптора,
 * который расшифровывает её только в рантайме. В декомпиляторе вместо текста виден мусор
 * и вызов метода с именем-мусором. Ключ у каждого класса свой.
 *
 * Алгоритм симметричный (XOR со скользящим ключом), расшифровка повторяет шифрование.
 */
final class StringCrypt {

    static int apply(ClassNode cn, Random rnd) {
        if ((cn.access & Opcodes.ACC_INTERFACE) != 0) return 0; // в интерфейс метод не вставить (до Java8 default)
        int key = rnd.nextInt(0x6FFFFFFF) + 0x1000;
        String decName = " " + Integer.toHexString(rnd.nextInt()); // имя-мусор, валидное в байткоде
        // проверим, есть ли вообще строки
        int count = 0;
        for (MethodNode mn : cn.methods) {
            if (mn.instructions == null) continue;
            for (AbstractInsnNode in : mn.instructions.toArray()) {
                if (in instanceof LdcInsnNode ldc && ldc.cst instanceof String s && !s.isEmpty()) {
                    int idx = rnd.nextInt(0xFFFF);
                    ldc.cst = enc(s, key, idx);
                    InsnList repl = new InsnList();
                    repl.add(intPush(key));
                    repl.add(intPush(idx));
                    repl.add(new MethodInsnNode(Opcodes.INVOKESTATIC, cn.name, decName,
                            "(Ljava/lang/String;II)Ljava/lang/String;", false));
                    mn.instructions.insert(ldc, repl);
                    count++;
                }
            }
        }
        if (count == 0) return 0;
        cn.methods.add(decryptor(cn.name, decName));
        return count;
    }

    /** Симметричное преобразование: строка <-> шифр. */
    static String enc(String s, int key, int idx) {
        char[] c = s.toCharArray();
        for (int i = 0; i < c.length; i++) {
            int k = key ^ (idx * 0x9E3779B1) ^ (i * 0x45D9F3B);
            c[i] = (char) (c[i] ^ (k & 0xFFFF));
        }
        return new String(c);
    }

    /** Генерирует статический метод-декриптор прямо в классе. */
    private static MethodNode decryptor(String owner, String name) {
        MethodNode mn = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                name, "(Ljava/lang/String;II)Ljava/lang/String;", null, null);
        InsnList ins = mn.instructions;
        // char[] c = s.toCharArray();  (slot 3)
        ins.add(new VarInsnNode(Opcodes.ALOAD, 0));
        ins.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/String", "toCharArray", "()[C", false));
        ins.add(new VarInsnNode(Opcodes.ASTORE, 3));
        // int i = 0; (slot 4)
        ins.add(new InsnNode(Opcodes.ICONST_0));
        ins.add(new VarInsnNode(Opcodes.ISTORE, 4));
        LabelNode loop = new LabelNode(), end = new LabelNode();
        Object[] frame = {"java/lang/String", Opcodes.INTEGER, Opcodes.INTEGER, "[C", Opcodes.INTEGER};
        ins.add(loop);
        ins.add(new FrameNode(Opcodes.F_NEW, 5, frame, 0, new Object[0]));
        // if (i >= c.length) goto end
        ins.add(new VarInsnNode(Opcodes.ILOAD, 4));
        ins.add(new VarInsnNode(Opcodes.ALOAD, 3));
        ins.add(new InsnNode(Opcodes.ARRAYLENGTH));
        ins.add(new JumpInsnNode(Opcodes.IF_ICMPGE, end));
        // k = key ^ (idx*0x9E3779B1) ^ (i*0x45D9F3B)
        ins.add(new VarInsnNode(Opcodes.ILOAD, 1));            // key
        ins.add(new VarInsnNode(Opcodes.ILOAD, 2));            // idx
        ins.add(new LdcInsnNode(0x9E3779B1));
        ins.add(new InsnNode(Opcodes.IMUL));
        ins.add(new InsnNode(Opcodes.IXOR));
        ins.add(new VarInsnNode(Opcodes.ILOAD, 4));            // i
        ins.add(new LdcInsnNode(0x45D9F3B));
        ins.add(new InsnNode(Opcodes.IMUL));
        ins.add(new InsnNode(Opcodes.IXOR));
        ins.add(new LdcInsnNode(0xFFFF));
        ins.add(new InsnNode(Opcodes.IAND));
        ins.add(new VarInsnNode(Opcodes.ISTORE, 5));           // k
        // c[i] = (char)(c[i] ^ k)
        ins.add(new VarInsnNode(Opcodes.ALOAD, 3));
        ins.add(new VarInsnNode(Opcodes.ILOAD, 4));
        ins.add(new VarInsnNode(Opcodes.ALOAD, 3));
        ins.add(new VarInsnNode(Opcodes.ILOAD, 4));
        ins.add(new InsnNode(Opcodes.CALOAD));
        ins.add(new VarInsnNode(Opcodes.ILOAD, 5));
        ins.add(new InsnNode(Opcodes.IXOR));
        ins.add(new InsnNode(Opcodes.I2C));
        ins.add(new InsnNode(Opcodes.CASTORE));
        // i++
        ins.add(new IincInsnNode(4, 1));
        ins.add(new JumpInsnNode(Opcodes.GOTO, loop));
        ins.add(end);
        ins.add(new FrameNode(Opcodes.F_NEW, 5, frame, 0, new Object[0]));
        // return new String(c)
        ins.add(new TypeInsnNode(Opcodes.NEW, "java/lang/String"));
        ins.add(new InsnNode(Opcodes.DUP));
        ins.add(new VarInsnNode(Opcodes.ALOAD, 3));
        ins.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/String", "<init>", "([C)V", false));
        ins.add(new InsnNode(Opcodes.ARETURN));
        mn.maxStack = 6;
        mn.maxLocals = 6;
        return mn;
    }

    static AbstractInsnNode intPush(int v) {
        if (v >= -1 && v <= 5) return new InsnNode(Opcodes.ICONST_0 + v);
        if (v >= Byte.MIN_VALUE && v <= Byte.MAX_VALUE) return new IntInsnNode(Opcodes.BIPUSH, v);
        if (v >= Short.MIN_VALUE && v <= Short.MAX_VALUE) return new IntInsnNode(Opcodes.SIPUSH, v);
        return new LdcInsnNode(v);
    }

    private StringCrypt() {}
    @SuppressWarnings("unused") private static final Type ignore = null;
}
