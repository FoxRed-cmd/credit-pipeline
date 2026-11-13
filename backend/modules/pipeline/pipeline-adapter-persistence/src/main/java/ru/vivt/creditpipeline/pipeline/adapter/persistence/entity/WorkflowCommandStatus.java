package ru.vivt.creditpipeline.pipeline.adapter.persistence.entity;

/** Состояние строки outbox: ждёт отправки, доставлена или исчерпала попытки. */
public enum WorkflowCommandStatus {
    PENDING,
    SENT,
    DEAD
}
