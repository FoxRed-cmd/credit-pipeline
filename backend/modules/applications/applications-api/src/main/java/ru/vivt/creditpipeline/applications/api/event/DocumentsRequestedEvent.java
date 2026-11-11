package ru.vivt.creditpipeline.applications.api.event;

import java.util.List;

/** Событие «пакет неполон»: клиенту нужно уведомление со списком недостающих типов. */
public record DocumentsRequestedEvent(
        long applicationId, long userId, String applicationNumber, List<String> documentTypes) {}
