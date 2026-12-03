package org.frc5572.robotools;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import org.frc5572.robotools.autolog.AutoLogGenerator;
import org.frc5572.robotools.emptyio.GenerateEmptyIOGenerator;
import org.frc5572.robotools.typestate.TypeStateBuilderGenerator;

/**
 * Annotation processor for checks. Used by VS Code.
 */
public class RobotProcessor extends AbstractProcessor {

    private AnnotationGenerator[] generators = new AnnotationGenerator[] {
        // @formatter:off
        new GenerateEmptyIOGenerator(), 
        new TypeStateBuilderGenerator(),
        new AutoLogGenerator(),
        // @formatter:on
    };

    /** Initialization function */
    @Override
    public synchronized void init(ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        for (var gen : generators) {
            gen.init(processingEnv);
        }
    }

    /**
     * Supports whatever Java version the compiler does, so builds don't warn on newer Java (WPILib
     * 2026 uses Java 17, 2027 uses Java 25).
     */
    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {
        return Arrays.stream(generators).map(x -> x.getAnnotationQualifiedName())
            .collect(Collectors.toSet());
    }

    /**
     * Process all elements.
     *
     * <p>
     * Always returns {@code false} so annotations are never claimed. Claiming would stop javac from
     * passing them to later processors, e.g. AdvantageKit's own {@code @AutoLog} processor, which
     * {@link AutoLogGenerator} defers to when it is present.
     */
    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        for (TypeElement annotation : annotations) {
            String name = annotation.getQualifiedName().toString();
            for (var gen : generators) {
                if (gen.getAnnotationQualifiedName().equals(name)) {
                    gen.generate(annotation, roundEnv);
                }
            }
        }
        return false;
    }

}
