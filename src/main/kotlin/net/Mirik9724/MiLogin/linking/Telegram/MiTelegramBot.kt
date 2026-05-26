// Внутри метода consume(update: Update) твоего ТГ-бота:
    if (messageText.startsWith("/link.yml")) {
    val args = messageText.split(" ")
    if (args.size == 2) {
        val code = args[1]

        // Ищем ник игрока по коду подтверждения в памяти прокси
        val minecraftNick = MiLogin.tgCodes[code]

        if (minecraftNick != null) {
            // Если нашли — привязываем через твою универсальную функцию!
            updatePlayerData(minecraftNick) {
                tgId = chatId
            }
            // Удаляем использованный код из памяти
            MiLogin.tgCodes.remove(code)

            sendNotification(chatId, "✅ Аккаунт $minecraftNick успешно привязан к вашему Telegram!")
            MiLogin.log.info("Telegram: Игрок $minecraftNick успешно подтвердил привязку бота.")
        } else {
            sendNotification(chatId, "❌ Ошибка: Неверный или истекший код подтверждения! Сгенерируйте новый в игре через /link.yml tg")
        }
    } else {
        sendNotification(chatId, "Используйте: /link.yml <код_из_игры>")
    }
}
