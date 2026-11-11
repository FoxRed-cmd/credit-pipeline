package ru.vivt.creditpipeline.config.web;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** Общие ProblemDetail-ответы, чтобы 403 не собирался в двух местах по-разному. */
final class ApiProblems {

    static ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatus(status);
        problem.setType(URI.create(type));
        problem.setTitle(title);
        problem.setDetail(detail);
        return problem;
    }

    static ProblemDetail forbidden() {
        return problem(
                HttpStatus.FORBIDDEN,
                "/errors/forbidden",
                "Доступ запрещён",
                "Роль пользователя не позволяет выполнить операцию");
    }

    static ProblemDetail unauthorized() {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.UNAUTHORIZED);
        problem.setTitle("Требуется аутентификация");
        problem.setDetail("Токен отсутствует, просрочен или подписан чужим ключом");
        return problem;
    }

    private ApiProblems() {}
}
