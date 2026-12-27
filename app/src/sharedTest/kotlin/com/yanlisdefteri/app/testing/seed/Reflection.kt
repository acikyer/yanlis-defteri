package com.yanlisdefteri.app.testing.seed

// Üretim kodu değişmeden özel alanlara ulaşmak için yansıma kullanılır.
internal fun Any.property(name: String): Any {
    val getter = "get" + name.replaceFirstChar(Char::uppercaseChar)
    return checkNotNull(javaClass.getMethod(getter).invoke(this))
}

internal fun Any.fields(): List<String> = javaClass.declaredFields.map { it.name }

internal fun Any.field(name: String) = javaClass.getDeclaredField(name).apply { isAccessible = true }

internal fun Any.read(name: String): Any? = field(name).get(this)

internal fun Any.write(
    name: String,
    value: Any?,
) = field(name).set(this, value)
