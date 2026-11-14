package ru.vivt.creditpipeline.config.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.boot.jackson.JacksonMixin;
import ru.vivt.creditpipeline.api.model.IdentityChallengeDto;

/**
 * В обычном профиле {@code debugCode} отсутствует, а не сериализуется как
 * {@code "debugCode": null} (ADR 0012).
 */
@JacksonMixin(IdentityChallengeDto.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
abstract class IdentityChallengeJsonMixin {}
