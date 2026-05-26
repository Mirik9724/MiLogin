package net.Mirik9724.MiLogin.linking

import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import net.Mirik9724.MiLogin.MiLogin
import net.Mirik9724.MiLogin.MiLogin.Companion.data
import net.Mirik9724.MiLogin.MiLogin.Companion.cache
import net.Mirik9724.MiLogin.updatePlayerData
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor

class UnlinkCommand : SimpleCommand {

    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()
        val args = invocation.arguments()

        if (source !is Player) {
            source.sendMessage(Component.text("Команда только для игроков!").color(NamedTextColor.RED))
            return
        }

        val nick = source.username.toString()

        if (MiLogin.Companion.isOnCooldown(nick)) {
            source.sendMessage(Component.text(data["wait3Sec"] ?: "Подождите!").color(NamedTextColor.RED))
            return
        }
        MiLogin.Companion.updateCooldown(nick)

        // Проверяем аргументы (должно быть либо 1, либо 2 с конфирмом)
        if (args.isEmpty() || args.size > 2) {
            source.sendMessage(Component.text("Использование: /unlink <tg | ds> [confirm]").color(NamedTextColor.RED))
            return
        }

        val type = args[0].lowercase()
        val isConfirm = args.size == 2 && args[1].lowercase() == "confirm"

        val playerData = cache[nick]
        if (playerData == null) {
            source.sendMessage(Component.text("Ваш профиль не найден в базе данных!").color(NamedTextColor.RED))
            return
        }

        when (type) {
            "tg", "telegram" -> {
                if (playerData.tgId.isEmpty()) {
                    source.sendMessage(Component.text("У вас не привязан Telegram аккаунт!").color(NamedTextColor.RED))
                    return
                }

                if (!isConfirm) {
                    source.sendMessage(Component.text("⚠️ Вы уверены, что хотите отвязать Telegram?").color(NamedTextColor.GOLD)
                        .append(Component.text("\nДля подтверждения введите: /unlink tg confirm").color(NamedTextColor.RED)))
                    return
                }

                // Отвязываем: затираем только tgId
                val oldTgId = playerData.tgId
                updatePlayerData(nick) {
                    tgId = ""
                }
                source.sendMessage(Component.text("Telegram аккаунт успешно отвязан!").color(NamedTextColor.GREEN))
                MiLogin.tgBot?.sendNotification(oldTgId, "⚠️ Ваш аккаунт Telegram был отвязан от игрового профиля Minecraft ($nick).")
            }
            "ds", "discord" -> {
                if (playerData.dsId.isEmpty()) {
                    source.sendMessage(Component.text("У вас не привязан Discord аккаунт!").color(NamedTextColor.RED))
                    return
                }

                if (!isConfirm) {
                    source.sendMessage(Component.text("⚠️ Вы уверены, что хотите отвязать Discord?").color(NamedTextColor.GOLD)
                        .append(Component.text("\nДля подтверждения введите: /unlink ds confirm").color(NamedTextColor.RED)))
                    return
                }

                val oldDsId = playerData.dsId
                updatePlayerData(nick) {
                    dsId = ""
                }
                source.sendMessage(Component.text("Discord аккаунт успешно отвязан!").color(NamedTextColor.GREEN))
                MiLogin.dsBot?.sendNotification(oldDsId, "⚠️ Ваш аккаунт Discord был отвязан от игрового профиля Minecraft ($nick).")
            }
            else -> {
                source.sendMessage(Component.text("Неизвестный тип аккаунта! Используйте tg или ds.").color(NamedTextColor.RED))
            }
        }
    }
}
