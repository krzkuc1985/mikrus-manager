package dev.kkucharski.mikrusmanager.data.mapper

import dev.kkucharski.mikrusmanager.data.remote.dto.LogEntryDto
import dev.kkucharski.mikrusmanager.domain.model.LogEntry

fun LogEntryDto.toDomain(): LogEntry = LogEntry(
    id = id,
    task = task,
    whenCreated = whenCreated,
    whenDone = whenDone,
    output = output,
)
