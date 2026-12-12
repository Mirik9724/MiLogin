package net.Mirik9724.MiLogin;

import com.google.inject.Inject
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.plugin.Dependency
import com.velocitypowered.api.plugin.Plugin
import com.velocitypowered.api.proxy.ProxyServer
import com.velocitypowered.api.scheduler.ScheduledTask
import net.Mirik9724.MiLogin.MiLogin.Companion.cache
import net.Mirik9724.MiLogin.MiLogin.Companion.saveData
import net.Mirik9724.api.copyFileFromJar
import net.Mirik9724.api.loadYmlFile
import net.elytrium.limboapi.api.LimboSessionHandler
import net.Mirik9724.api.logInit
import net.Mirik9724.api.tryCreatePath
import net.Mirik9724.api.updateYmlFromJar
import net.elytrium.limboapi.api.Limbo
import net.elytrium.limboapi.api.LimboFactory
import net.elytrium.limboapi.api.chunk.Dimension
import net.elytrium.limboapi.api.chunk.VirtualWorld
import net.elytrium.limboapi.api.command.LimboCommandMeta
import net.elytrium.limboapi.api.event.LoginLimboRegisterEvent
import net.elytrium.limboapi.api.player.GameMode
import net.elytrium.limboapi.api.player.LimboPlayer
import net.kyori.adventure.bossbar.BossBar
import net.kyori.adventure.text.Component
import net.kyori.adventure.title.Title
import net.kyori.adventure.title.TitlePart
import org.slf4j.Logger
import java.io.File
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Consumer
import kotlin.jvm.java

fun updatePlayerData(name: String, block: MiData.() -> Unit) {
    val playerData = cache.getOrPut(name) { MiData() }
    playerData.block()
    saveData()
}

@Plugin(
    id = "milogin",
    name = "MiLogin",
    version = BuildConstants.VERSION,
    description = "s",
    url = "https://github.com/Mirik9724/MiLogin",
    authors = ["Mirik9724"],
    dependencies = [
        Dependency(id = "limboapi"),
        Dependency(id = "mirikapi"),
        Dependency(id = "whitelist-ultra", optional = true)
    ]
)
class MiLogin @Inject constructor(private val server: ProxyServer) {

    var wluInstaled = false

    companion object {
        internal lateinit var salt: ByteArray
        internal var data = mapOf<String, String>()
        internal var lData = mapOf<String, String>()

        lateinit var lFactory: Limbo
        lateinit var log: Logger
        lateinit var factory: LimboFactory
        val notLoged = ConcurrentHashMap.newKeySet<String>()
        val authTimers = ConcurrentHashMap<String, ScheduledTask>()
        val bossBars = ConcurrentHashMap<String, BossBar>()
        val loginAttempts = ConcurrentHashMap<String, Int>()

        lateinit var instance: MiLogin

        val tgCodes = ConcurrentHashMap<String, String>()
        val dsCodes = ConcurrentHashMap<String, String>()

        val commandCooldown = ConcurrentHashMap<String, Long>()
        val cooldownTimeMs = 3000L

        var maxAttempts: Int = 3
        val pth = "plugins/MiLogin/"
        val dtFile = File(pth+"data.json")


        val sltFl = File(pth + "salt.txt")
        val conf = "config.yml"
        val lind = "link.yml"

        lateinit var cache: MutableMap<String, MiData>
        private val gson = com.google.gson.GsonBuilder().setPrettyPrinting().create()

        fun isOnCooldown(nick: String): Boolean {
            val now = System.currentTimeMillis()
            val last = commandCooldown.getOrDefault(nick, 0L)

            return now - last < cooldownTimeMs
        }

        fun updateCooldown(nick: String) {
            commandCooldown[nick] = System.currentTimeMillis()
        }

        fun setupData() {
            if (!dtFile.exists()) {
                dtFile.parentFile.mkdirs()
                cache = mutableMapOf()
                saveData()
            } else {
                val type = object : com.google.gson.reflect.TypeToken<MutableMap<String, MiData>>() {}.type
                cache = dtFile.reader().use { gson.fromJson(it, type) } ?: mutableMapOf()
            }
        }

        fun saveData() {
            try {
                val jsonString = gson.toJson(cache)
                dtFile.writeText(jsonString)
            } catch (e: Exception) {
                log.error("Error: ", e)
            }
        }




        fun isRegistered(nick: String): Boolean = nick in cache
    }

    private fun initLimbo() {
        val loginWorld: VirtualWorld = factory.createVirtualWorld(
            Dimension.THE_END,
            0.0, 64.0, 0.0,
            0f, 0f
        )

        val block = factory.createSimpleBlock("minecraft:barrier")

        loginWorld!!.setBlock(0, 63, 0, block)

        loginWorld!!.setBlock(0, 64, 1, block)
        loginWorld!!.setBlock(1, 64, 0, block)
        loginWorld!!.setBlock(-1, 64, 0, block)
        loginWorld!!.setBlock(0, 64, -1, block)
        loginWorld!!.setBlock(1, 64, -1, block)
        loginWorld!!.setBlock(1, 64, 1, block)
        loginWorld!!.setBlock(-1, 64, 1, block)
        loginWorld!!.setBlock(-1, 64, -1, block)

        loginWorld!!.setBlock(0, 65, 1, block)
        loginWorld!!.setBlock(1, 65, 0, block)
        loginWorld!!.setBlock(-1, 65, 0, block)
        loginWorld!!.setBlock(0, 65, -1, block)
        loginWorld!!.setBlock(1, 65, -1, block)
        loginWorld!!.setBlock(1, 65, 1, block)
        loginWorld!!.setBlock(-1, 65, 1, block)
        loginWorld!!.setBlock(-1, 65, -1, block)

        loginWorld!!.setBlock(0, 66, 0, block)

        val loginMeta = LimboCommandMeta(listOf("login", "l", "log"))
        val regMeta = LimboCommandMeta(listOf("register", "reg", "r"))
        val changeMeta = LimboCommandMeta(listOf("change"))

        lFactory = factory.createLimbo(loginWorld).setName("loginWorld").setGameMode(GameMode.ADVENTURE)
            .registerCommand(loginMeta)
            .registerCommand(regMeta)
            .registerCommand(changeMeta)
    }

    @Subscribe
    fun onProxyInitialization(event: ProxyInitializeEvent) {
        log = logInit("MiLogin")
        instance = this

        factory = server.pluginManager
            .getPlugin("limboapi")
            .flatMap { it.getInstance() }
            .orElseThrow() as LimboFactory
        initLimbo()
        log.info("OK Limbo")

        tryCreatePath(File(pth))

        copyFileFromJar(conf,pth, this::class.java.classLoader)
        updateYmlFromJar(conf, pth + conf, this::class.java.classLoader)

        copyFileFromJar(lind,pth, this::class.java.classLoader)
        updateYmlFromJar(lind, pth + lind, this::class.java.classLoader)

        data = loadYmlFile(pth+conf)

        lData = loadYmlFile(pth+lind)

        if (sltFl.exists() && sltFl.length() > 0) {
            salt = sltFl.readBytes()
        } else {
            salt = generateSalt()
            sltFl.writeBytes(salt)
        }

        server.commandManager.register(server.commandManager.metaBuilder("change").plugin(this).build(),
            ChaC())
//        server.commandManager.register(
//            server.commandManager.metaBuilder("link").plugin(this).build(),
//            LinkCommand()
//        )
        log.info("Registered command")

        wluInstaled = server.pluginManager.getPlugin("whitelist-ultra").isPresent

        instance = this
        setupData()

//        if(data["linking"]!! == "true"){
//            startDiscordBot(вф)
//        }

        maxAttempts = data["limitOfErrors"]?.toIntOrNull() ?: 3

        log.info("Plugin ON")
    }

    @Subscribe
    fun onLoginLimboRegister(event: LoginLimboRegisterEvent) {
        event.addOnJoinCallback {
            if(wluInstaled == true){
                if(net.Mirik9724.whitelist_ultra.Velocity.VelocityPlayerLoginListener.instance.check(event.player.username) == false){
                    event.player.disconnect(net.Mirik9724.api.toMM(net.Mirik9724.whitelist_ultra.WLUCore.gT("kick")))
                    return@addOnJoinCallback
                }
            }
            val player = event.player
            notLoged.add(event.player.username.toString())

            val sessionHandler = object : LimboSessionHandler {
                private var currentLimboPlayer: LimboPlayer? = null

                override fun onChat(chat: String) {

                    if (chat.startsWith("/")) {
                        val full = chat.removePrefix("/")
                        val parts = full.split(" ")
                        val cmd = parts[0].lowercase()
                        val args = parts.drop(1).toTypedArray()

                        when (cmd) {
                            "login", "l", "log" -> LogC(player.getRemoteAddress().getAddress().getHostAddress().toString()).li(player, args, server, currentLimboPlayer)
                            "register", "reg", "r" -> RegC(player.getRemoteAddress().getAddress().getHostAddress().toString()).li(player, args, currentLimboPlayer)
                        }
                    } else {}
                }

                override fun onSpawn(limboServer: Limbo?, limboPlayer: LimboPlayer?) {
                    super.onSpawn(limboServer, limboPlayer)
                    this.currentLimboPlayer = limboPlayer

                    val nick = player.username
                    val timeToLogin = data["timeToLogin"]?.toLong() ?: 120L
                    val scheduler = this@MiLogin.server.scheduler
                    val startTime = System.currentTimeMillis()

                    val bossBar = BossBar.bossBar(
                        Component.text("${timeToLogin}s"),
                        1.0f,
                        BossBar.Color.RED,
                        BossBar.Overlay.PROGRESS
                    )
                    player.showBossBar(bossBar)
                    bossBars[nick] = bossBar

                    val task = scheduler.buildTask(this@MiLogin, Consumer<ScheduledTask> { taskRef ->
                        if (!notLoged.contains(nick) || !player.isActive) {
                            taskRef.cancel()
                            authTimers.remove(nick)
                            bossBars.remove(nick)?.let { player.hideBossBar(it) }
                            return@Consumer
                        }

                        val elapsed = (System.currentTimeMillis() - startTime) / 1000
                        val remaining = timeToLogin - elapsed

                        if (remaining <= 0) {
                            taskRef.cancel()
                            authTimers.remove(nick)
                            bossBars.remove(nick)
                            player.hideBossBar(bossBar)
                            player.disconnect(Component.text(data["timeOut"]!!))
                            return@Consumer
                        }

                        val progress = (remaining.toFloat() / timeToLogin.toFloat()).coerceIn(0f, 1f)
                        bossBar.progress(progress)
                        bossBar.name(Component.text("${remaining}s"))
                    })
                        .repeat(1, java.util.concurrent.TimeUnit.SECONDS)
                        .schedule()

                    authTimers[nick] = task

                    val titleTimes = Title.Times.times(
                        Duration.ofSeconds(1),
                        Duration.ofHours(1),
                        Duration.ofSeconds(1)
                    )

                    if (!isRegistered(nick)) {
                        player.sendTitlePart(TitlePart.TIMES, titleTimes)
                        player.sendTitlePart(TitlePart.TITLE, Component.text(data["reg.main"]!!))
                        player.sendTitlePart(TitlePart.SUBTITLE, Component.text(data["reg.litl"]!!))
                    } else {
                        player.sendTitlePart(TitlePart.TIMES, titleTimes)
                        player.sendTitlePart(TitlePart.TITLE, Component.text(data["log.main"]!!))
                        player.sendTitlePart(TitlePart.SUBTITLE, Component.text(data["log.litl"]!!))
                    }
                }
            }

            fun isSessionExpired(nick: String, ip: String): Boolean {
                val dataEntry = cache[nick] ?: return true

                if (dataEntry.time.isEmpty()) return true

                if (dataEntry.ip.isEmpty() || dataEntry.ip != ip) {
                    return true
                }

                val savedTime = LocalDateTime.parse(dataEntry.time)

                val sessionMinutes = data["timeLiveSession"]!!.toLong()
                val expireTime = savedTime.plusMinutes(sessionMinutes)

                return LocalDateTime.now().isAfter(expireTime)
            }

            if(!isSessionExpired(player.username.toString(), player.getRemoteAddress().getAddress().getHostAddress().toString())) {
                factory.passLoginLimbo(player);
            }
            else{
                lFactory.spawnPlayer(player, sessionHandler)
            }
//            else {
//                lFactory.spawnPlayer(player, sessionHandler)
//
//                val timeToLogin = data["timeToLogin"]?.toLong() ?: 120
//
//                val scheduler = server.scheduler
//                val startTime = System.currentTimeMillis()
//
//                val bossBar = BossBar.bossBar(
//                    Component.text(timeToLogin.toString() +"s"),
//                    1.0f,
//                    BossBar.Color.RED,
//                    BossBar.Overlay.PROGRESS
//                )
//                player.showBossBar(bossBar)
//
//                bossBars[player.username.toString()] = bossBar
//
//                val task = scheduler.buildTask(this, Consumer<ScheduledTask> { taskRef ->
//
//                    val elapsed = (System.currentTimeMillis() - startTime) / 1000
//                    val remaining = timeToLogin - elapsed
//
//                    if (remaining <= 0) {
//                        player.hideBossBar(bossBar)
//
//                        player.disconnect(Component.text(data["timeOut"]!!))
//
//                        bossBars.remove(player.username.toString())
//                        authTimers.remove(player.username.toString())
//
//                        taskRef.cancel()
//                        return@Consumer
//                    }
//
//                    val progress = remaining.toFloat() / timeToLogin.toFloat()
//
//                    bossBar.progress(progress)
//                    bossBar.name(Component.text(remaining.toString() + "s"))
//                })
//                    .repeat(1, java.util.concurrent.TimeUnit.SECONDS)
//                    .schedule()
//
//                authTimers[player.username.toString()] = task
//
//                val titleTimes = Title.Times.times(
//                    Duration.ofSeconds(1),
//                    Duration.ofHours(1),
//                    Duration.ofSeconds(1)
//                )
//
//                if (!isRegistered(player.username.toString())) {
//                    player.sendTitlePart(TitlePart.TIMES, titleTimes)
//
//                    player.sendTitlePart(TitlePart.TITLE, Component.text(data["reg.main"]!!))
//                    player.sendTitlePart(TitlePart.SUBTITLE, Component.text(data["reg.litl"]!!))
//                } else {
//                    player.sendTitlePart(TitlePart.TIMES, titleTimes)
//
//                    player.sendTitlePart(TitlePart.TITLE, Component.text(data["log.main"]!!))
//                    player.sendTitlePart(TitlePart.SUBTITLE, Component.text(data["log.litl"]!!))
//                }
//            }
        }
    }

//    @Subscribe
//    fun onProxyShutdown(event: ProxyShutdownEvent) {
//        stopDiscordBot()
//    }

    @Subscribe
    fun onDisconnect(event: DisconnectEvent) {
        val player = event.player
        val nick = player.username.toString()

        MiLogin.authTimers[nick]?.cancel()
        MiLogin.authTimers.remove(nick)

        MiLogin.bossBars[nick]?.let {
            player.hideBossBar(it)
            MiLogin.bossBars.remove(nick)
        }

        MiLogin.loginAttempts.remove(nick)
        MiLogin.commandCooldown.remove(nick)
        MiLogin.notLoged.remove(nick)
    }
}
