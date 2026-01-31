package buildsrc

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Detects Podman on macOS and provides environment variables for Testcontainers compatibility.
 *
 * On macOS with Podman:
 * - Detects the Podman socket via `podman machine inspect`
 * - Provides DOCKER_HOST and TESTCONTAINERS_RYUK_DISABLED environment variables
 *
 * These env vars are applied when running jOOQ generation in a subprocess,
 * eliminating the need for ~/.testcontainers.properties or shell profile setup.
 */
object PodmanSupport {

    /**
     * Returns environment variables needed for Testcontainers to work with Podman.
     * Returns empty map if Docker is available or Podman is not detected.
     */
    fun getEnvironment(): Map<String, String> {
        // If Docker socket exists, no special config needed
        if (File("/var/run/docker.sock").exists()) {
            return emptyMap()
        }

        // Try to detect Podman socket
        val podmanSocket = detectPodmanSocket() ?: return emptyMap()

        println("🦭 Detected Podman, socket: $podmanSocket")

        return mapOf(
            "DOCKER_HOST" to "unix://$podmanSocket",
            // Ryuk (cleanup daemon) can't mount the Podman socket on macOS
            "TESTCONTAINERS_RYUK_DISABLED" to "true"
        )
    }

    /**
     * Attempts to get the Podman machine socket path via `podman machine inspect`.
     * Returns null if Podman is not installed or no machine is running.
     */
    private fun detectPodmanSocket(): String? {
        return try {
            val process = ProcessBuilder("podman", "machine", "inspect")
                .redirectErrorStream(true)
                .start()

            val completed = process.waitFor(10, TimeUnit.SECONDS)
            if (!completed || process.exitValue() != 0) {
                return null
            }

            val output = process.inputStream.bufferedReader().readText()
            val mapper = ObjectMapper()
            val machines: JsonNode = mapper.readTree(output)

            // Find running machine and extract socket path
            for (machine in machines) {
                val state = machine.path("State").asText()
                if (state == "running") {
                    val socketPath = machine.path("ConnectionInfo")
                        .path("PodmanSocket")
                        .path("Path")
                        .asText()
                    if (socketPath.isNotEmpty() && File(socketPath).exists()) {
                        return socketPath
                    }
                }
            }
            null
        } catch (e: Exception) {
            // Podman not installed or other error - fall back to default behavior
            null
        }
    }
}
