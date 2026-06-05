package dev.slne.surf.rtp.command

import dev.jorel.commandapi.kotlindsl.commandTree
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.paper.command.executors.playerExecutorSuspend
import dev.slne.surf.rtp.listener.PlayerListener

fun rtpCommand() = commandTree("rtp") {
    withPermission("surf.rtp.command")
    playerExecutorSuspend { player, arguments ->
        player.sendText {
            appendInfoPrefix()
            info("Du wirst zu einem zufälligen Ort teleportiert. Bitte warte einen Moment...")
        }

        val safe = PlayerListener.findSafeSpawnLocation(player.world)

        player.teleportAsync(safe).thenRun {
            player.sendText {
                appendSuccessPrefix()
                success("Du wurdest zu einem zufälligen Ort teleportiert.")
            }
        }
    }
}