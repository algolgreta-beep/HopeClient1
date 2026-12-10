package dev.hope.obf;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.util.Random;

/**
 * Обфускация целочисленных констант: значение v заменяется на (v^r), r, IXOR.
 * В декомпиляторе вместо «magic = 1337» появляется арифметика с мусорными числами.
 * Преобразование не добавляет переходов, поэтому карта фреймов остаётся валидной.
 */
final class Constants {

    static int apply(ClassNode cn, Random rnd) {
        int n = 0;
        for (MethodNode mn : cn.methods) {
            if (mn.instructions == null) continue;
            for (AbstractInsnNode in : mn.instructions.toArray()) {
                Integer v = intOf(in);
                if (v == null) continue;
                // мелочь не трогаем — только раздует код без пользы
                if (v >= -1 && v <= 1) continue;
                int r = rnd.nextInt();
                InsnList repl = new InsnList();
                repl.add(StringCrypt.intPush(v ^ r));
                repl.add(StringCrypt.intPush(r));
                repl.add(new InsnNode(Opcodes.IXOR));
                mn.instructions.insert(in, repl);
                mn.instructions.remove(in);
                n++;
            }
        }
        return n;
    }

    private static Integer intOf(AbstractInsnNode in) {
        int op = in.getOpcode();
        if (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) return op - Opcodes.ICONST_0;
        if (in instanceof IntInsnNode ii && (op == Opcodes.BIPUSH || op == Opcodes.SIPUSH)) return ii.operand;
        if (in instanceof LdcInsnNode ldc && ldc.cst instanceof Integer i) return i;
        return null;
    }

    private Constants() {}
}
