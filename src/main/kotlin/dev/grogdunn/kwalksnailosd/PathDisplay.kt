package dev.grogdunn.kwalksnailosd

import java.nio.file.Path

fun Path.displayName(): String = (fileName ?: this).toString()
