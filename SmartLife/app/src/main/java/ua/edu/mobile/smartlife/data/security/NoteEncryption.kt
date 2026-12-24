package ua.edu.mobile.smartlife.data.security

/**
 * Практичне завдання 5.7: шифрування нотаток записів у базі Room.
 *
 * У стовпці note зберігається "enc:v1:" + Base64(IV + шифротекст AES-GCM). Префікс дозволяє
 * відрізнити зашифровану нотатку від старої відкритої (записаної до появи шифрування),
 * а номер версії — за потреби змінити формат у майбутньому.
 */
object NoteEncryption {
    const val PREFIX = "enc:v1:"
    const val UNREADABLE = "🔒 Нотатку неможливо розшифрувати"

    fun isEncrypted(stored: String): Boolean = stored.startsWith(PREFIX)

    /** Порожню нотатку не шифруємо: зберігати нічого. */
    fun encrypt(note: String, cipher: TextCipher): String =
        if (note.isEmpty()) "" else PREFIX + cipher.encrypt(note)

    /**
     * Стара відкрита нотатка повертається як є; зашифрована — розшифровується.
     * Якщо ключ втрачено (наприклад, після перевстановлення застосунку), показуємо пояснення.
     */
    fun decrypt(stored: String, cipher: TextCipher): String =
        if (!isEncrypted(stored)) stored
        else cipher.decrypt(stored.removePrefix(PREFIX)) ?: UNREADABLE
}
