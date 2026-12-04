plugins { id("org.jetbrains.kotlin.jvm") }
kotlin {
    jvmToolchain(17)
    sourceSets.named("test") { kotlin.srcDir(rootProject.file("tests")) }
}
val smokeTest by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Run standalone inbox and account-isolation smoke checks"
    dependsOn(tasks.named("testClasses"))
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("InboxSmokeKt")
}
tasks.named("check") { dependsOn(smokeTest) }
