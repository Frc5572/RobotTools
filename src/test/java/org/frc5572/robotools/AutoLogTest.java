package org.frc5572.robotools;

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;
import javax.tools.JavaFileObject;
import org.junit.Test;
import com.google.testing.compile.Compilation;
import com.google.testing.compile.JavaFileObjects;

/** Test for AdvantageKit's {@code @AutoLog} */
public class AutoLogTest {

    // @formatter:off
    private static final JavaFileObject ANNOTATION = JavaFileObjects.forSourceLines(
        "org.littletonrobotics.junction.AutoLog",
        "package org.littletonrobotics.junction;",
        "import java.lang.annotation.*;",
        "@Target(ElementType.TYPE)",
        "@Retention(RetentionPolicy.SOURCE)",
        "public @interface AutoLog {}"
    );

    private static final JavaFileObject LOG_TABLE = JavaFileObjects.forSourceLines(
        "org.littletonrobotics.junction.LogTable",
        "package org.littletonrobotics.junction;",
        "public class LogTable {",
        "    public void put(String key, boolean v) {}",
        "    public void put(String key, double v) {}",
        "    public void put(String key, double[] v) {}",
        "    public void put(String key, String v) {}",
        "    public boolean get(String key, boolean d) { return d; }",
        "    public double get(String key, double d) { return d; }",
        "    public double[] get(String key, double[] d) { return d; }",
        "    public String get(String key, String d) { return d; }",
        "}"
    );

    private static final JavaFileObject LOGGABLE_INPUTS = JavaFileObjects.forSourceLines(
        "org.littletonrobotics.junction.inputs.LoggableInputs",
        "package org.littletonrobotics.junction.inputs;",
        "import org.littletonrobotics.junction.LogTable;",
        "public interface LoggableInputs {",
        "    void toLog(LogTable table);",
        "    void fromLog(LogTable table);",
        "}"
    );
    // @formatter:on

    private Compilation compile(JavaFileObject... inputs) {
        JavaFileObject[] all = new JavaFileObject[inputs.length + 3];
        all[0] = ANNOTATION;
        all[1] = LOG_TABLE;
        all[2] = LOGGABLE_INPUTS;
        System.arraycopy(inputs, 0, all, 3, inputs.length);
        return javac().withProcessors(new RobotProcessor()).compile(all);
    }

    /** Matches the output of AdvantageKit's own processor for a nested inputs class. */
    @Test
    public void generatesAutoLoggedForNestedClass() {
        // @formatter:off
        JavaFileObject input = JavaFileObjects.forSourceLines(
            "frc.robot.GyroIO",
            "package frc.robot;",
            "import org.littletonrobotics.junction.AutoLog;",
            "public interface GyroIO {",
            "    @AutoLog",
            "    public static class GyroInputs {",
            "        public boolean connected = false;",
            "        public double yawVelocityRadPerSec = 0.0;",
            "        public double[] yawRads = new double[] {};",
            "        public String name = \"\";",
            "    }",
            "}"
        );
        // @formatter:on

        Compilation compilation = compile(input);

        assertThat(compilation).succeeded();
        var generated = assertThat(compilation)
            .generatedSourceFile("frc/robot/GyroInputsAutoLogged").contentsAsUtf8String();
        generated.contains("public class GyroInputsAutoLogged extends GyroIO.GyroInputs "
            + "implements LoggableInputs, Cloneable");
        generated.contains("table.put(\"Connected\", connected);");
        generated.contains("table.put(\"YawVelocityRadPerSec\", yawVelocityRadPerSec);");
        generated.contains("yawRads = table.get(\"YawRads\", yawRads);");
        generated.contains("name = table.get(\"Name\", name);");
        generated.contains("copy.connected = this.connected;");
        generated.contains("copy.yawRads = this.yawRads.clone();");
        generated.contains("copy.name = this.name;");
        generated.contains("return copy;");
    }

    /** Non-private fields of superclasses are logged; private ones are skipped. */
    @Test
    public void includesNonPrivateSuperclassFields() {
        // @formatter:off
        JavaFileObject base = JavaFileObjects.forSourceLines(
            "frc.robot.BaseInputs",
            "package frc.robot;",
            "public class BaseInputs {",
            "    public double voltage = 0.0;",
            "    private double hidden = 0.0;",
            "}"
        );
        JavaFileObject input = JavaFileObjects.forSourceLines(
            "frc.robot.ArmInputs",
            "package frc.robot;",
            "import org.littletonrobotics.junction.AutoLog;",
            "@AutoLog",
            "public class ArmInputs extends BaseInputs {",
            "    public double angle = 0.0;",
            "}"
        );
        // @formatter:on

        Compilation compilation = compile(base, input);

        assertThat(compilation).succeeded();
        var generated = assertThat(compilation).generatedSourceFile("frc/robot/ArmInputsAutoLogged")
            .contentsAsUtf8String();
        generated.contains("table.put(\"Angle\", angle);");
        generated.contains("table.put(\"Voltage\", voltage);");
        generated.doesNotContain("Hidden");
    }

    /** Boxed types are rejected with a suggestion. */
    @Test
    public void rejectsBoxedTypes() {
        // @formatter:off
        JavaFileObject input = JavaFileObjects.forSourceLines(
            "frc.robot.BadInputs",
            "package frc.robot;",
            "import org.littletonrobotics.junction.AutoLog;",
            "@AutoLog",
            "public class BadInputs {",
            "    public Double value = 0.0;",
            "}"
        );
        // @formatter:on

        Compilation compilation = compile(input);

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("Did you mean to use \"double\" instead?");
    }

    /** Unsupported java.* types are rejected. */
    @Test
    public void rejectsUnsupportedJavaTypes() {
        // @formatter:off
        JavaFileObject input = JavaFileObjects.forSourceLines(
            "frc.robot.BadInputs",
            "package frc.robot;",
            "import org.littletonrobotics.junction.AutoLog;",
            "@AutoLog",
            "public class BadInputs {",
            "    public java.util.List<Double> values = null;",
            "}"
        );
        // @formatter:on

        Compilation compilation = compile(input);

        assertThat(compilation).failed();
        assertThat(compilation).hadErrorContaining("is not supported");
    }
}
