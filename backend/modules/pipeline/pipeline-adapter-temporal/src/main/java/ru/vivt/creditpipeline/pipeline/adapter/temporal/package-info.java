/**
 * Temporal-адаптер: воркфлоу, активности, воркер и клиент команд. Единственный слой
 * модуля, который знает про SDK; сценарии видят только порты {@code
 * ApplicationWorkflowGateway} и {@code CommandSender}.
 */
package ru.vivt.creditpipeline.pipeline.adapter.temporal;
