import dev.slne.surf.api.gradle.util.registerRequired
import dev.slne.surf.api.gradle.util.withSurfApiBukkit

plugins {
    id("dev.slne.surf.api.gradle.paper-plugin")
}

group = "dev.slne.surf.rtp"
version = findProperty("version") as String

surfPaperPluginApi {
    mainClass("dev.slne.surf.rtp.PaperMain")
    generateLibraryLoader(false)
    foliaSupported(true)

    useCanvasMc()

    serverDependencies {
        registerRequired("LuckPerms")
    }

    authors.add("red")
}