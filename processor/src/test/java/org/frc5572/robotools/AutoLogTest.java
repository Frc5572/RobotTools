package org.frc5572.robotools;

import static com.google.testing.compile.CompilationSubject.assertThat;
import static com.google.testing.compile.Compiler.javac;
import java.util.Set;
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
        "    public <U extends org.wpilib.units.Unit> void putMeasure(String key,",
        "        org.wpilib.units.Measure<U> v) {}",
        "    public <U extends org.wpilib.units.Unit, M extends org.wpilib.units.Measure<U>>",
        "        M getMeasure(String key, M d) { return d; }",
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
    /** 2026 LogTable: generic put/get for unit measures, no putMeasure. */
    private static final JavaFileObject LOG_TABLE_2026 = JavaFileObjects.forSourceLines(
        "org.littletonrobotics.junction.LogTable",
        "package org.littletonrobotics.junction;",
        "public class LogTable {",
        "    public <U extends edu.wpi.first.units.Unit> void put(String key,",
        "        edu.wpi.first.units.Measure<U> v) {}",
        "    public <U extends edu.wpi.first.units.Unit, M extends edu.wpi.first.units.Measure<U>>",
        "        M get(String key, M d) { return d; }",
        "}"
    );

    private static final JavaFileObject UNIT = JavaFileObjects.forSourceLines(
        "org.wpilib.units.Unit",
        "package org.wpilib.units;",
        "public class Unit {}"
    );

    private static final JavaFileObject MEASURE = JavaFileObjects.forSourceLines(
        "org.wpilib.units.Measure",
        "package org.wpilib.units;",
        "public interface Measure<U extends Unit> {}"
    );

    private static final JavaFileObject ANGLE = JavaFileObjects.forSourceLines(
        "org.wpilib.units.measure.Angle",
        "package org.wpilib.units.measure;",
        "public record Angle(double value) implements org.wpilib.units.Measure<org.wpilib.units.Unit> {}"
    );
    // @formatter:on

    private Compilation compile(JavaFileObject... inputs) {
        JavaFileObject[] all = new JavaFileObject[inputs.length + 5];
        all[0] = ANNOTATION;
        all[1] = LOG_TABLE;
        all[2] = LOGGABLE_INPUTS;
        all[3] = UNIT;
        all[4] = MEASURE;
        System.arraycopy(inputs, 0, all, 5, inputs.length);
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

    /** WPILib 2027 measures are logged with putMeasure/getMeasure, like AdvantageKit does. */
    @Test
    public void logsMeasuresWithMeasureMethods() {
        // @formatter:off
        JavaFileObject input = JavaFileObjects.forSourceLines(
            "frc.robot.ArmInputs",
            "package frc.robot;",
            "import org.littletonrobotics.junction.AutoLog;",
            "import org.wpilib.units.measure.Angle;",
            "@AutoLog",
            "public class ArmInputs {",
            "    public Angle position = new Angle(0.0);",
            "    public double current = 0.0;",
            "}"
        );
        // @formatter:on

        Compilation compilation = compile(ANGLE, input);

        assertThat(compilation).succeededWithoutWarnings();
        var generated = assertThat(compilation)
            .generatedSourceFile("frc/robot/ArmInputsAutoLogged").contentsAsUtf8String();
        generated.contains("table.putMeasure(\"Position\", position);");
        generated.contains("position = table.getMeasure(\"Position\", position);");
        generated.contains("table.put(\"Current\", current);");
        generated.contains("copy.position = this.position;");
    }

    /** WPILib 2026 units keep plain put/get, and mutable measures are deep-copied. */
    @Test
    public void handles2026UnitsLikeAdvantageKit2026() {
        // @formatter:off
        JavaFileObject unit = JavaFileObjects.forSourceLines(
            "edu.wpi.first.units.Unit",
            "package edu.wpi.first.units;",
            "public class Unit {}"
        );
        JavaFileObject measure = JavaFileObjects.forSourceLines(
            "edu.wpi.first.units.Measure",
            "package edu.wpi.first.units;",
            "public interface Measure<U extends Unit> {}"
        );
        JavaFileObject mutable = JavaFileObjects.forSourceLines(
            "edu.wpi.first.units.MutableMeasure",
            "package edu.wpi.first.units;",
            "public class MutableMeasure<U extends Unit> implements Measure<U> {",
            "    public MutableMeasure<U> mutableCopy() { return this; }",
            "}"
        );
        JavaFileObject input = JavaFileObjects.forSourceLines(
            "frc.robot.ArmInputs",
            "package frc.robot;",
            "import edu.wpi.first.units.*;",
            "import org.littletonrobotics.junction.AutoLog;",
            "@AutoLog",
            "public class ArmInputs {",
            "    public Measure<Unit> position = null;",
            "    public MutableMeasure<Unit> velocity = null;",
            "}"
        );
        // @formatter:on

        // Compile without the 2027 org.wpilib.units stubs, as a 2026 project would.
        Compilation compilation = javac().withProcessors(new RobotProcessor()).compile(ANNOTATION,
            LOG_TABLE_2026, LOGGABLE_INPUTS, unit, measure, mutable, input);

        assertThat(compilation).succeeded();
        var generated = assertThat(compilation)
            .generatedSourceFile("frc/robot/ArmInputsAutoLogged").contentsAsUtf8String();
        generated.contains("table.put(\"Position\", position);");
        generated.contains("velocity = table.get(\"Velocity\", velocity);");
        generated.contains("copy.position = this.position;");
        generated.contains("copy.velocity = this.velocity.mutableCopy();");
    }

    /**
     * RobotProcessor must not claim @AutoLog, or processors after it (AdvantageKit's) never see it.
     */
    @Test
    public void doesNotClaimAutoLogFromLaterProcessors() {
        // @formatter:off
        JavaFileObject input = JavaFileObjects.forSourceLines(
            "frc.robot.SimpleInputs",
            "package frc.robot;",
            "import org.littletonrobotics.junction.AutoLog;",
            "@AutoLog",
            "public class SimpleInputs {",
            "    public double value = 0.0;",
            "}"
        );
        // @formatter:on

        java.util.List<String> seen = new java.util.ArrayList<>();
        javax.annotation.processing.Processor later =
            new javax.annotation.processing.AbstractProcessor() {
                @Override
                public Set<String> getSupportedAnnotationTypes() {
                    return Set.of("org.littletonrobotics.junction.AutoLog");
                }

                @Override
                public javax.lang.model.SourceVersion getSupportedSourceVersion() {
                    return javax.lang.model.SourceVersion.latestSupported();
                }

                @Override
                public boolean process(Set<? extends javax.lang.model.element.TypeElement> annos,
                    javax.annotation.processing.RoundEnvironment roundEnv) {
                    annos.forEach(a -> seen.add(a.getQualifiedName().toString()));
                    return false;
                }
            };

        Compilation compilation = javac().withProcessors(new RobotProcessor(), later)
            .compile(ANNOTATION, LOG_TABLE, LOGGABLE_INPUTS, UNIT, MEASURE, input);

        assertThat(compilation).succeeded();
        com.google.common.truth.Truth.assertThat(seen)
            .contains("org.littletonrobotics.junction.AutoLog");
    }
}
