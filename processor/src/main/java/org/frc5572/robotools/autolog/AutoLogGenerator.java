package org.frc5572.robotools.autolog;

import java.io.IOException;
import java.util.Map;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import org.frc5572.robotools.AnnotationGenerator;
import org.frc5572.robotools.Utilities;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

/**
 * Annotation Generator for AdvantageKit's {@code @AutoLog}.
 *
 * <p>
 * Produces the same {@code <Name>AutoLogged} classes as AdvantageKit's own {@code akit-autolog}
 * processor, but as part of an isolating (Gradle-incremental) processor. AdvantageKit's processor
 * is not incremental, and its presence forces Gradle to fully recompile every build.
 *
 * <p>
 * If AdvantageKit's processor is also on the annotation processor path, this generator does
 * nothing, so the two never try to write the same class.
 */
public class AutoLogGenerator implements AnnotationGenerator {

    private static final String AKIT_PROCESSOR =
        "org.littletonrobotics.junction.AutoLogAnnotationProcessor";

    private static final ClassName LOG_TABLE =
        ClassName.get("org.littletonrobotics.junction", "LogTable");
    private static final ClassName LOGGABLE_INPUTS =
        ClassName.get("org.littletonrobotics.junction.inputs", "LoggableInputs");

    private static final Map<String, String> UNLOGGABLE_TYPES_SUGGESTIONS =
        Map.ofEntries(Map.entry("java.lang.Byte[]", "byte[]"),
            Map.entry("java.lang.Boolean", "boolean"), Map.entry("java.lang.Integer", "int"),
            Map.entry("java.lang.Long", "long"), Map.entry("java.lang.Float", "float"),
            Map.entry("java.lang.Double", "double"), Map.entry("java.lang.Boolean[]", "boolean[]"),
            Map.entry("java.lang.Integer[]", "int[]"), Map.entry("java.lang.Long[]", "long[]"),
            Map.entry("java.lang.Float[]", "float[]"), Map.entry("java.lang.Double[]", "double[]"));

    /**
     * WPILib 2027+ units. Measure fields are logged with {@code putMeasure}/{@code getMeasure}, as
     * AdvantageKit 2027 does. 2026 units ({@code edu.wpi.first.units}) keep using plain
     * {@code put}/{@code get}. Which one applies is decided per field from the field's type, so
     * the same processor works for both seasons.
     */
    private static final String MEASURE = "org.wpilib.units.Measure";
    /** WPILib 2026 mutable measures, which need a deep copy in {@code clone()}. */
    private static final String MUTABLE_MEASURE_2026 = "edu.wpi.first.units.MutableMeasure";

    private ProcessingEnvironment processingEnv;
    private boolean akitProcessorPresent;
    /** Erased 2027 {@code Measure} type, or null if WPILib 2027 units aren't on the classpath. */
    private TypeMirror measureType;

    @Override
    public void init(ProcessingEnvironment env) {
        this.processingEnv = env;
        try {
            Class.forName(AKIT_PROCESSOR, false, AutoLogGenerator.class.getClassLoader());
            akitProcessorPresent = true;
        } catch (ClassNotFoundException e) {
            akitProcessorPresent = false;
        }
    }

    @Override
    public String getAnnotationQualifiedName() {
        return "org.littletonrobotics.junction.AutoLog";
    }

    @Override
    public void generate(TypeElement annotation, RoundEnvironment roundEnv) {
        if (akitProcessorPresent) {
            return;
        }
        for (Element element : roundEnv.getElementsAnnotatedWith(annotation)) {
            if (!(element instanceof TypeElement classElement)) {
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                    "@AutoLog can only be applied to a class", element);
                continue;
            }
            generateFor(classElement);
        }
    }

    private void generateFor(TypeElement classElement) {
        TypeElement measureElement = processingEnv.getElementUtils().getTypeElement(MEASURE);
        measureType = measureElement != null
            ? processingEnv.getTypeUtils().erasure(measureElement.asType()) : null;

        String autoLoggedName = classElement.getSimpleName() + "AutoLogged";
        String autoLoggedPackage = Utilities.getPackageName(classElement);
        ClassName autoLoggedType = ClassName.get(autoLoggedPackage, autoLoggedName);

        MethodSpec.Builder toLog = MethodSpec.methodBuilder("toLog").addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC).addParameter(LOG_TABLE, "table");
        MethodSpec.Builder fromLog = MethodSpec.methodBuilder("fromLog")
            .addAnnotation(Override.class).addModifiers(Modifier.PUBLIC)
            .addParameter(LOG_TABLE, "table");
        MethodSpec.Builder clone = MethodSpec.methodBuilder("clone").addModifiers(Modifier.PUBLIC)
            .returns(autoLoggedType)
            .addCode("$L copy = new $L();\n", autoLoggedName, autoLoggedName);

        boolean ok = true;
        TypeElement current = classElement;
        boolean inherited = false;
        while (current != null) {
            for (Element field : current.getEnclosedElements()) {
                if (field.getKind() != ElementKind.FIELD) {
                    continue;
                }
                if (inherited && field.getModifiers().contains(Modifier.PRIVATE)) {
                    continue;
                }
                ok &= addField(classElement, field, toLog, fromLog, clone);
            }
            TypeMirror superclass = current.getSuperclass();
            if (superclass.getKind() == TypeKind.DECLARED) {
                current = (TypeElement) processingEnv.getTypeUtils().asElement(superclass);
                inherited = true;
            } else {
                current = null;
            }
        }
        if (!ok) {
            return;
        }
        clone.addCode("return copy;\n");

        TypeSpec spec = TypeSpec.classBuilder(autoLoggedName).addModifiers(Modifier.PUBLIC)
            .superclass(classElement.asType()).addSuperinterface(LOGGABLE_INPUTS)
            .addSuperinterface(ClassName.get(Cloneable.class)).addMethod(toLog.build())
            .addMethod(fromLog.build()).addMethod(clone.build())
            .addOriginatingElement(classElement).build();

        try {
            JavaFile.builder(autoLoggedPackage, spec).build().writeTo(processingEnv.getFiler());
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                "Failed to write class", classElement);
            e.printStackTrace();
        }
    }

    private boolean addField(TypeElement classElement, Element field, MethodSpec.Builder toLog,
        MethodSpec.Builder fromLog, MethodSpec.Builder clone) {
        String name = field.getSimpleName().toString();
        String key = name.substring(0, 1).toUpperCase() + name.substring(1);
        TypeMirror type = field.asType();
        String typeName = type.toString();

        String suggestion = UNLOGGABLE_TYPES_SUGGESTIONS.get(typeName);
        if (suggestion != null
            || (typeName.startsWith("java") && !typeName.startsWith("java.lang.String"))) {
            String hint = suggestion != null ? "Did you mean to use \"" + suggestion + "\" instead?"
                : "\"" + typeName + "\" is not supported";
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                "[AutoLog] Unknown type for \"" + name + "\" from \""
                    + classElement.getSimpleName() + "\" (" + hint + ")",
                field);
            return false;
        }

        if (isMeasure(type)) {
            toLog.addCode("table.putMeasure($S, $L);\n", key, name);
            fromLog.addCode("$L = table.getMeasure($S, $L);\n", name, key, name);
        } else {
            toLog.addCode("table.put($S, $L);\n", key, name);
            fromLog.addCode("$L = table.get($S, $L);\n", name, key, name);
        }
        if (type.getKind() == TypeKind.ARRAY) {
            clone.addCode("copy.$L = this.$L.clone();\n", name, name);
        } else if (typeName.startsWith(MUTABLE_MEASURE_2026)) {
            clone.addCode("copy.$L = this.$L.mutableCopy();\n", name, name);
        } else {
            clone.addCode("copy.$L = this.$L;\n", name, name);
        }
        return true;
    }

    /** Whether {@code type} is a WPILib 2027+ {@code Measure} (immutable, so no deep copy). */
    private boolean isMeasure(TypeMirror type) {
        if (measureType == null || type.getKind() != TypeKind.DECLARED) {
            return false;
        }
        Types types = processingEnv.getTypeUtils();
        return types.isAssignable(types.erasure(type), measureType);
    }
}
