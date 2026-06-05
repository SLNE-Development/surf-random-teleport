package dev.slne.surf.rtp.listener

import com.github.shynixn.mccoroutine.folia.regionDispatcher
import com.github.shynixn.mccoroutine.folia.scope
import com.jeff_media.morepersistentdatatypes.DataType
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.api.core.util.random
import dev.slne.surf.api.paper.command.util.idOrThrow
import dev.slne.surf.api.paper.util.namespacedKey
import dev.slne.surf.rtp.plugin
import io.canvasmc.canvas.event.PlayerRespawnAsyncEvent
import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent
import kotlinx.coroutines.future.await
import kotlinx.coroutines.future.future
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

object PlayerListener : Listener {
    private val respawnLocationKey = namespacedKey("respawn_location")
    private val pendingSpawnLocations = ConcurrentHashMap<UUID, Location>()

    @EventHandler
    fun onRespawn(event: PlayerRespawnAsyncEvent) {
        val player = event.player

        if (event.isBedSpawn || event.isAnchorSpawn) {
            return
        }

        val respawn = player.persistentDataContainer.get(respawnLocationKey, DataType.LOCATION)

        if (respawn == null) {
            player.sendText {
                appendErrorPrefix()
                error("Beim Respawn ist ein Fehler aufgetreten. Bitte kontaktiere den Support.")
            }
            return
        }

        event.respawnLocation = respawn
    }

    @Suppress("UnstableApiUsage")
    @EventHandler
    fun onInitialSpawn(event: AsyncPlayerSpawnLocationEvent) {
        if (!event.isNewPlayer) {
            return
        }

        val safeLocation = plugin.scope.future {
            withTimeoutOrNull(5.seconds) {
                findSafeSpawnLocation(event.spawnLocation.world)
            } ?: event.spawnLocation
        }.join()

        pendingSpawnLocations[event.connection.profile.idOrThrow()] = safeLocation
        event.spawnLocation = safeLocation
    }

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        val location = pendingSpawnLocations.remove(event.player.uniqueId) ?: return
        event.player.persistentDataContainer.set(respawnLocationKey, DataType.LOCATION, location)
    }

    private val UNSAFE_BIOMES = setOf("ocean", "river", "swamp", "lush_caves")
    private val UNSAFE_GROUND = setOf(
        Material.LAVA, Material.WATER, Material.FIRE,
        Material.SOUL_FIRE, Material.POWDER_SNOW, Material.MAGMA_BLOCK, Material.CACTUS
    )

    private val MAX_COORD = 29_999_984

    suspend fun findSafeSpawnLocation(world: World): Location {
        val border = world.worldBorder

        val minX = maxOf(
            border.center.x - border.size / 2.0,
            -MAX_COORD.toDouble()
        )

        val maxX = minOf(
            border.center.x + border.size / 2.0,
            MAX_COORD.toDouble()
        )

        val minZ = maxOf(
            border.center.z - border.size / 2.0,
            -MAX_COORD.toDouble()
        )

        val maxZ = minOf(
            border.center.z + border.size / 2.0,
            MAX_COORD.toDouble()
        )

        while (true) {
            val x = random.nextInt(minX.toInt(), maxX.toInt() + 1)
            val z = random.nextInt(minZ.toInt(), maxZ.toInt() + 1)

            val chunkX = x shr 4
            val chunkZ = z shr 4

            world.getChunkAtAsync(chunkX, chunkZ).await()

            val location = withContext(plugin.regionDispatcher(world, chunkX, chunkZ)) {
                val y = world.getHighestBlockYAt(x, z)
                val ground = world.getBlockAt(x, y, z).type
                val loc = Location(world, x + 0.5, y + 1.0, z + 0.5)

                val safe = ground.isSolid &&
                        ground !in UNSAFE_GROUND &&
                        world.getBlockAt(x, y + 1, z).type.isAir &&
                        world.getBlockAt(x, y + 2, z).type.isAir &&
                        UNSAFE_BIOMES.none {
                            world.getBiome(x, y, z).key.toString().lowercase().contains(it)
                        } &&
                        world.worldBorder.isInside(loc)

                if (safe) loc else null
            }

            if (location != null) {
                return location
            }
        }
    }
}