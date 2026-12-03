## Usage

The same release works with WPILib 2026 (Java 17) and WPILib 2027 (Java 25); no configuration is
needed when switching seasons.

In `build.gradle`, add the following

```
repositories {
    mavenLocal()
    maven { url 'https://jitpack.io' }
}
```

Then add the following lines in the dependencies block, using the same version for both

```
implementation 'com.github.Frc5572.RobotTools:annotations:main-SNAPSHOT'
annotationProcessor 'com.github.Frc5572.RobotTools:processor:main-SNAPSHOT'
```

`annotations` holds the annotations used in robot code (`@GenerateEmptyIO`, `@TypeStateBuilder`,
etc. in `org.frc5572.robotools.annotations`). `processor` generates code from them; never add it as
`implementation`, or it will be packaged into the robot jar.

### AdvantageKit `@AutoLog`

The processor also handles AdvantageKit's `@AutoLog`, producing the same `*AutoLogged` classes.
Unlike AdvantageKit's own processor, it supports Gradle incremental compilation. To use it, remove
`annotationProcessor "org.littletonrobotics.akit:akit-autolog:..."`. If AdvantageKit's processor is
still present, RobotTools leaves `@AutoLog` to it.

Units fields are handled the same way AdvantageKit's processor for each season handles them:
2027 units (`org.wpilib.units.Measure` and subtypes such as `Angle`) are logged with
`putMeasure`/`getMeasure`; 2026 units (`edu.wpi.first.units`) use `put`/`get`, and
`MutableMeasure` fields are deep-copied in `clone()`.

Gradle only compiles incrementally if *every* annotation processor supports it. WPILib's Epilogue
processor (`annotationProcessor wpi.java.deps.wpilibAnnotations()`) does not, so remove it if you
don't use `@Logged`.

### Local testing

`./gradlew publishToMavenLocal` publishes both modules as `test-SNAPSHOT`.
