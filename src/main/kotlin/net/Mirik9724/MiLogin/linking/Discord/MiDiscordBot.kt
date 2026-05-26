package net.Mirik9724.MiLogin.linking.Discord

import net.Mirik9724.MiLogin.MiLogin
import net.Mirik9724.MiLogin.MiLogin.Companion.dsCodes
import net.dv8tion.io.github.classgraph.ClassGraph
import net.dv8tion.jda.api.entities.channel.channeltype.ChannelType
import net.dv8tion.jda.api.events.message.MessageReceivedEvent
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent
import net.dv8tion.jda.api.hooks.ListenerAdapter
import net.dv8tion.jda.api.interactions.components.buttons.Button
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import kotlin.random.Random

class MiDiscordBot : ListenerAdapter() {

    // Переменная для хранения запущенного инстанса бота (чтобы можно было его выключить при выключении плагина)
    private var jda: JDA? = null

    fun startDiscordBot(token: String) {
        try {
            jda = JDABuilder.createDefault(token)
                // ИНТЕНТЫ: Обязательно включаем чтение сообщений и ЛС
                .enableIntents(
                    GatewayIntent.MESSAGE_CONTENT,   // Нужно для чтения текста /link <код>
                    GatewayIntent.DIRECT_MESSAGES   // Нужно для получения сообщений в ЛС
                )
                // Оптимизация: отключаем ненужный кэш, чтобы бот не жрал много оперативной памяти
                .disableCache(
                    CacheFlag.VOICE_STATE,
                    CacheFlag.EMOJI,
                    CacheFlag.STICKER,
                    CacheFlag.SCHEDULED_EVENTS
                )
                // РЕГИСТРАЦИЯ СЛУШАТЕЛЯ: Подключаем ваш класс MiDiscordBot
                .addEventListeners(MiDiscordBot())
                .build()

            // Ждем, пока бот полностью загрузится и подключится к серверам Discord
            jda?.awaitReady()
            println("[MiLogin] Discord-бот успешно запущен и готов к работе!")

        } catch (e: Exception) {
            println("[MiLogin] Ошибка при запуске Discord-бота: ${e.message}")
            e.printStackTrace()
        }
    }

    // Метод для безопасного отключения бота при выключении сервера (в @Subscribe event: ProxyShutdownEvent)
    fun stopDiscordBot() {
        jda?.shutdown()
        println("[MiLogin] Discord-бот успешно отключен.")
    }


    override fun onMessageReceived(event: MessageReceivedEvent) {
        if (event.author.isBot) return
        if (!event.isFromType(ChannelType.PRIVATE)) return

        val message = event.message.contentRaw.trim()
        if (!message.startsWith("/link")) return

        val parts = message.split("\\s+".toRegex())
        if (parts.size != 2) {
            event.channel.sendMessage("❌ Неверный формат! Используйте: `/link <код>`").queue()
            return
        }

        val code = parts[1]
        val nick = dsCodes[code]

        if (nick == null) {
            event.channel.sendMessage("❌ Неверный или истекший код подтверждения!").queue()
            return
        }

        dsCodes.remove(code)
        val discordId = event.author.id

        // TODO: Сохранить привязку (nick <-> discordId) в БД

        event.channel.sendMessage("✅ Аккаунт **$nick** успешно привязан к вашему Discord!")
            .addActionRow(
                Button.danger("reset_pwd_req:$nick", "🔄 Сбросить пароль"),
                Button.secondary("cancel_reset", "Отмена")
            )
            .queue()
    }

    override fun onButtonInteraction(event: ButtonInteractionEvent) {
        if (!event.isFromType(ChannelType.PRIVATE)) return

        val buttonId = event.componentId

        when {
            buttonId.startsWith("reset_pwd_req:") -> {
                val nick = buttonId.substringAfter("reset_pwd_req:")

                event.reply("⚠️ Вы уверены, что хотите сбросить пароль для аккаунта **$nick**?\n" +
                        "Это действие сгенерирует новый пароль и кикнет вас с сервера, если вы в игре.")
                    .setEphemeral(true)
                    .addActionRow(
                        Button.danger("reset_pwd_confirm:$nick", "Да, сбросить пароль"),
                        Button.secondary("reset_pwd_cancel", "Отмена")
                    )
                    .queue()
            }

            buttonId.startsWith("reset_pwd_confirm:") -> {
                val nick = buttonId.substringAfter("reset_pwd_confirm:")

                val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
                val newPassword = (1..8).map { chars[Random.nextInt(chars.length)] }.joinToString("")

                // TODO: Обновить пароль в вашей системе авторизации/БД

                val optionalPlayer = MiLogin.proxy.getPlayer(nick)
                var wasKicked = false

                if (optionalPlayer.isPresent) {
                    val player = optionalPlayer.get()
                    val kickReason = Component.text("Ваш пароль был сброшен через Discord!\n")
                        .color(NamedTextColor.RED)
                        .append(Component.text("Новый пароль отправлен вам в ЛС.").color(NamedTextColor.GRAY))

                    player.disconnect(kickReason)
                    wasKicked = true
                }

                val kickStatus = if (wasKicked) "\n➔ Игрок был кикнут с сервера." else ""
                event.editMessage("✅ Пароль успешно сброшен!$kickStatus\n\n🔑 Ваш новый пароль: ` $newPassword `\n*Используйте его для входа.*")
                    .setComponents()
                    .queue()
            }

            buttonId == "reset_pwd_cancel" || buttonId == "cancel_reset" -> {
                event.editMessage("❌ Действие отменено.")
                    .setComponents()
                    .queue()
                event.hook.deleteOriginal().queue()
            }
        }
    }
}
