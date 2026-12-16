plugins {
	java
	id("net.fabricmc.fabric-loom-remap") version "1.19.+"
	id("ploceus") version "1.19.+"
	id("io.github.p03w.machete") version "2.+"
	id("io.freefair.lombok") version "9.0.+"
}

repositories {
	maven("https://maven.fabricmc.net")
	maven("https://maven.ornithemc.net/releases")
	maven("https://moehreag.duckdns.org/maven/releases")
	mavenCentral()
}

val minecraftVersion = "1.8.9"
val osl = "0.22.2"

group = project.property("maven_group")!!
version = "${project.property("version")}+$minecraftVersion"
base.archivesName = project.property("archives_base_name").toString()

// OneClient / Ornithe current use Calamus intermediary generation 2
ploceus {
	setIntermediaryGeneration(2)
}

loom {
	mods {
		create("rwaypoints") {
			sourceSet("main")
		}
	}
}

dependencies {
	minecraft("com.mojang:minecraft:$minecraftVersion")
	// OneConfig (provided at runtime by OneClient) - only needed to compile the config screen integration
	compileOnly(fileTree("libs/oneconfig") { include("*.jar") })
	// Feather gen1 names re-keyed onto Calamus gen2 intermediary (see mappings/compose_mappings.py),
	// so the existing sources compile unchanged while the output targets gen2.
	mappings(files("mappings/feather-gen1-on-calamus-gen2.jar"))

	modImplementation("net.fabricmc:fabric-loader:${project.property("fabric_loader")}")

	// LWJGL 2 API (mouse wheel) for compiling only: OneClient provides it at runtime through Pylon
	compileOnly("io.github.moehreag:legacy-lwjgl3:1.2.11+$minecraftVersion") {
		isTransitive = false
	}

	ploceus.dependOsl(osl)

	implementation(include("org.joml:joml:1.10.8")!!)
}

configurations.configureEach {
	exclude("org.lwjgl.lwjgl")
	resolutionStrategy {
		dependencySubstitution {
			substitute(module("io.netty:netty-all:4.0.23.Final")).using(module("io.netty:netty-all:4.1.9.Final"))
		}
		force("io.netty:netty-all:4.1.9.Final")
	}
}

tasks.processResources {
	inputs.property("version", version)

	filesMatching("fabric.mod.json") {
		expand("version" to version)
	}
}

tasks.withType(JavaCompile::class).configureEach {
	options.encoding = "UTF-8"
	options.release = 17
}

java {
	sourceCompatibility = JavaVersion.VERSION_17
	targetCompatibility = JavaVersion.VERSION_17
}
