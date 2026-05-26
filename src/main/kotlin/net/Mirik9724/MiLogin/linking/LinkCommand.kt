package net.Mirik9724.MiLogin.linking

import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import net.Mirik9724.MiLogin.MiLogin
import net.Mirik9724.MiLogin.MiLogin.Companion.data
import net.Mirik9724.MiLogin.MiLogin.Companion.tgCodes
import net.Mirik9724.MiLogin.MiLogin.Companion.dsCodes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import kotlin.random.Random

class LinkCommand : SimpleCommand {

    override fun execute(invocation: SimpleCommand.Invocation) {
        val source = invocation.source()
        val args = invocation.arguments()

        if (source !is Player) {
            source.sendMessage(Component.text("Эта команда доступна только игрокам!").color(NamedTextColor.RED))
            return
        }

        val nick = source.username.toString()

        if (MiLogin.Companion.isOnCooldown(nick)) {
            source.sendMessage(Component.text(data["wait3Sec"] ?: "Подождите 3 секунды!").color(NamedTextColor.RED))
            return
        }
        MiLogin.Companion.updateCooldown(nick)

        if (args.size != 1) {
            source.sendMessage(Component.text("Использование: /link <tg | ds>").color(NamedTextColor.RED))
            return
        }

        val type = args[0].lowercase()
        // Генерируем случайный 6-значный код
        val code = Random.nextInt(100000, 999999).toString()

        when (type) {
            "tg", "telegram" -> {
                // Удаляем старые коды этого игрока из мапы, если они были
                tgCodes.values.remove(nick)
                tgCodes[code] = nick

                source.sendMessage(Component.text("Ваш код подтверждения: ").color(NamedTextColor.GRAY)
                    .append(Component.text(code).color(NamedTextColor.GOLD))
                    .append(Component.text("\nНапишите боту в Telegram: /link $code").color(NamedTextColor.GRAY)))
            }
            "ds", "discord" -> {
                dsCodes.values.remove(nick)
                dsCodes[code] = nick

                source.sendMessage(Component.text("Ваш код подтверждения: ").color(NamedTextColor.GRAY)
                    .append(Component.text(code).color(NamedTextColor.GOLD))
                    .append(Component.text("\nНапишите боту в Discord: /link $code").color(NamedTextColor.GRAY)))
            }
            else -> {
                source.sendMessage(Component.text("Неизвестный тип привязки! Используйте 'tg' или 'ds'.").color(NamedTextColor.RED))
            }
        }
    }
}
