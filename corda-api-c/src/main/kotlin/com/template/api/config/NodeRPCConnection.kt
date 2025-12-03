package com.template.api.config

import net.corda.client.rpc.CordaRPCClient
import net.corda.client.rpc.CordaRPCConnection
import net.corda.core.messaging.CordaRPCOps
import net.corda.core.utilities.NetworkHostAndPort
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Lazy
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class WebConfig {
    @Bean
    fun corsConfigurer(): WebMvcConfigurer {
        return object : WebMvcConfigurer {
            override fun addCorsMappings(registry: CorsRegistry) {
                registry.addMapping("/**").allowedOrigins("*").allowedMethods("*")
            }
        }
    }
}

@Configuration
class NodeRPCConnection(
    @Value("\${corda.rpc.host}") private val host: String,
    @Value("\${corda.rpc.port}") private val port: Int,
    @Value("\${corda.rpc.username}") private val username: String,
    @Value("\${corda.rpc.password}") private val password: String
) {
    @Bean(name = ["proxy"])
    @Lazy    // biar Spring gak langsung konek saat startup
    fun proxy(): CordaRPCOps {
        val client = CordaRPCClient(NetworkHostAndPort(host, port))
        val connection: CordaRPCConnection = client.start(username, password)
        return connection.proxy
    }
}
