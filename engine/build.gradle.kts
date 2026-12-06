plugins { kotlin("jvm") }
kotlin { jvmToolchain(17) }
tasks.register<JavaExec>("verifyGame") { dependsOn("testClasses"); classpath = sourceSets["test"].runtimeClasspath; mainClass.set("org.jmc.secrethitler.GameChecksKt") }
tasks.register<JavaExec>("verifyBots") { dependsOn("testClasses"); classpath = sourceSets["test"].runtimeClasspath; mainClass.set("org.jmc.secrethitler.BotChecksKt") }
