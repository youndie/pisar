package io.github.youndie.pisar.mcp

import io.github.youndie.kore.mcp.KoreMcpConfig
import io.github.youndie.kore.mcp.installKoreMcp
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.net.BindException

/**
 * The MCP server inside the app's process (research D4): streamable HTTP on loopback only, mounted with
 * kore-mcp, which checks the bearer [token] on the transport's own route (research §1.3, consequence 2),
 * and a refusal of any request that carries an `Origin` on the same route node — MCP clients send none,
 * browsers always do, and kore-mcp 0.1.17 alone lets a foreign one through (consequence 4). The tools are
 * read-only ([PisarTools]).
 */
public class PisarMcpServer(
    private val tools: PisarTools,
    private val token: String,
    private val port: Int = DEFAULT_PORT,
) : AutoCloseable {
    private var server: EmbeddedServer<*, *>? = null
    private var scope: CoroutineScope? = null

    /**
     * Starts listening; returns the port, which is the one asked for unless that was 0. A port another
     * program holds is an [IOException]: Ktor reports it as its start's coroutine cancelled, with the
     * bind failure somewhere down the causes, which a caller should not have to dig for.
     *
     * The engine runs in a scope of its own (B-37). CIO's server coroutine is launched in the server's
     * parent context and throws the bind failure again there; with no handler that went to the global one
     * — a stack trace in the app, and in a test JVM the next coroutine test's failure. Here the bind
     * failure, already this method's [IOException], is dropped, and anything else the engine throws is
     * one line on stderr.
     */
    public fun start(): Int {
        val engineScope = CoroutineScope(SupervisorJob() + engineFailures)
        val started = engineScope.embeddedServer(CIO, host = LOOPBACK, port = port) { module() }
        try {
            started.start(wait = false)
            val bound =
                runBlocking {
                    started.engine
                        .resolvedConnectors()
                        .first()
                        .port
                }
            server = started
            scope = engineScope
            return bound
        } catch (e: CancellationException) {
            started.stop(gracePeriodMillis = 0, timeoutMillis = 500)
            engineScope.cancel()
            val cause = generateSequence<Throwable>(e) { it.cause }.firstOrNull { it is BindException }
            throw IOException("cannot listen on $LOOPBACK:$port: ${cause?.message ?: e.message}", e)
        }
    }

    override fun close() {
        server?.stop(gracePeriodMillis = 100, timeoutMillis = 1_000)
        server = null
        scope?.cancel()
        scope = null
    }

    private val engineFailures =
        CoroutineExceptionHandler { _, e ->
            if (generateSequence(e) { it.cause }.none { it is BindException }) {
                System.err.println("pisar: the MCP server's engine failed: $e")
            }
        }

    private fun Application.module() {
        routing {
            route(KoreMcpConfig.DEFAULT_PATH) {
                install(
                    createRouteScopedPlugin("RefuseBrowserOrigins") {
                        onCall { call ->
                            if (call.request.headers["Origin"] != null) {
                                call.respondText(
                                    """{"error":"origin refused"}""",
                                    ContentType.Application.Json,
                                    HttpStatusCode.Forbidden,
                                )
                            }
                        }
                    },
                )
            }
        }
        installKoreMcp(
            KoreMcpConfig(token = token, allowedHosts = listOf(LOOPBACK, "localhost")),
            Implementation(name = "pisar", version = VERSION),
        ) { this@PisarMcpServer.tools.addTo(this) }
    }

    public companion object {
        public const val LOOPBACK: String = "127.0.0.1"

        /** Daisy's is 54321 (research §1.6); pisar keeps clear of it. */
        public const val DEFAULT_PORT: Int = 54_329
        public const val VERSION: String = "0.1"
    }
}
