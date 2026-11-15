/**
 * Copyright (C) 2026 Maanrifa Bacar Ali
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.dokka)
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.vanniktech.mavenPublish)
}

group = projectProperty("group").get()
version = libs.versions.yeek.get()

kotlin {
    explicitApi()

    compilerOptions {
        languageVersion = KotlinVersion.KOTLIN_2_4
        apiVersion = KotlinVersion.KOTLIN_2_4
        allWarningsAsErrors = true
        progressiveMode = true

        freeCompilerArgs.run {
            add("-Xreturn-value-checker=full")
            add("-Xcontext-sensitive-resolution")
        }
    }

    jvmToolchain {
        languageVersion = JavaLanguageVersion.of(libs.versions.jvm.toolchain.get())
    }
}

dependencies {
    implementation(libs.snakeyaml.engine)
    testImplementation(libs.kotlin.test)
}

tasks.test {
    useJUnitPlatform()
}

///////////////////////////////////////////////////////////////////////////
// Documentation
///////////////////////////////////////////////////////////////////////////

dokka {
    moduleName = projectProperty("name")

    dokkaPublications.html {
        failOnWarning = true
    }

    dokkaSourceSets.configureEach {
        sourceLink {
            localDirectory = layout.projectDirectory.dir("src")
            remoteUrl(projectProperty("website").map { "$it/tree/main/src" })
            remoteLineSuffix = "#L"
        }
    }

    pluginsConfiguration.html {
        val inceptionYear = projectProperty("inceptionYear")
        val devName = projectProperty("dev.name")

        footerMessage = inceptionYear.zip(devName) { year, name ->
            "© $year $name"
        }
    }
}

///////////////////////////////////////////////////////////////////////////
// Publishing
///////////////////////////////////////////////////////////////////////////

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    pom {
        val website = projectProperty("website")

        name = projectProperty("name")
        description = projectProperty("description")
        url = website
        inceptionYear = projectProperty("inceptionYear")

        licenses {
            license {
                name = projectProperty("license.name")
                url = website.map { "$it/blob/main/LICENSE" }
            }
        }

        developers {
            developer {
                id = projectProperty("dev.id")
                name = projectProperty("dev.name")
                url = projectProperty("dev.url")
            }
        }

        scm {
            val repository = website.map { it.removePrefix("https://") }

            url = website
            connection = repository.map { "scm:git:https://$it.git" }
            developerConnection = repository.map { "scm:git:ssh://git@$it.git" }
        }
    }
}

///////////////////////////////////////////////////////////////////////////
// Helpers
///////////////////////////////////////////////////////////////////////////

fun projectProperty(name: String): Provider<String> = providers.gradleProperty("project.$name")
