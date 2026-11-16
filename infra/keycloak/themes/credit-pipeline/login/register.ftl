<#import "template.ftl" as layout>
<#global authEyebrow = msg("cpEyebrow.register")>
<#global authSubtitle = msg("cpRegisterSubtitle")>
<#-- Регистрация только для клиентов: почта (она же логин), пароль, имя и фамилия.
     Поля «имя пользователя» нет: realm.registrationEmailAsUsername = true (ADR 0020). -->
<@layout.registrationLayout displayMessage=messagesPerField.exists('global'); section>
    <#if section = "header">
        ${msg("registerTitle")}
    <#elseif section = "form">
        <form id="kc-register-form" class="auth-form" action="${url.registrationAction}" method="post"
              onsubmit="var b = this.querySelector('[type=submit]'); if (b) { b.disabled = true; } return true;">
            <div class="auth-form__grid">
                <div class="field<#if messagesPerField.existsError('firstName')> is-invalid</#if>">
                    <label class="field__label" for="firstName">${msg("firstName")}</label>
                    <input type="text" id="firstName" name="firstName" class="input"
                           value="${(register.formData.firstName)!''}"
                           autofocus autocomplete="given-name"
                           aria-invalid="<#if messagesPerField.existsError('firstName')>true</#if>" />
                    <#if messagesPerField.existsError('firstName')>
                        <span id="input-error-first-name" class="field__error" aria-live="polite">
                            ${kcSanitize(messagesPerField.get('firstName'))?no_esc}
                        </span>
                    </#if>
                </div>

                <div class="field<#if messagesPerField.existsError('lastName')> is-invalid</#if>">
                    <label class="field__label" for="lastName">${msg("lastName")}</label>
                    <input type="text" id="lastName" name="lastName" class="input"
                           value="${(register.formData.lastName)!''}"
                           autocomplete="family-name"
                           aria-invalid="<#if messagesPerField.existsError('lastName')>true</#if>" />
                    <#if messagesPerField.existsError('lastName')>
                        <span id="input-error-last-name" class="field__error" aria-live="polite">
                            ${kcSanitize(messagesPerField.get('lastName'))?no_esc}
                        </span>
                    </#if>
                </div>

                <div class="field span-2<#if messagesPerField.existsError('email')> is-invalid</#if>">
                    <label class="field__label" for="email">${msg("email")}</label>
                    <input type="email" id="email" name="email" class="input"
                           value="${(register.formData.email)!''}"
                           autocomplete="email" dir="ltr"
                           aria-invalid="<#if messagesPerField.existsError('email')>true</#if>" />
                    <#if messagesPerField.existsError('email')>
                        <span id="input-error-email" class="field__error" aria-live="polite">
                            ${kcSanitize(messagesPerField.get('email'))?no_esc}
                        </span>
                    <#else>
                        <span class="field__hint">${msg("cpEmailHint")}</span>
                    </#if>
                </div>

                <div class="field span-2<#if messagesPerField.existsError('password')> is-invalid</#if>">
                    <label class="field__label" for="password">${msg("password")}</label>
                    <div class="input-affix" dir="ltr">
                        <input type="password" id="password" class="input" name="password"
                               autocomplete="new-password"
                               aria-invalid="<#if messagesPerField.existsError('password','password-confirm')>true</#if>" />
                        <button class="input-affix__toggle" type="button" aria-label="${msg('showPassword')}"
                                aria-controls="password" data-password-toggle
                                data-icon-show="fa fa-eye" data-icon-hide="fa fa-eye-slash"
                                data-label-show="${msg('showPassword')}" data-label-hide="${msg('hidePassword')}">
                            <i class="fa fa-eye" aria-hidden="true"></i>
                        </button>
                    </div>
                    <#if messagesPerField.existsError('password')>
                        <span id="input-error-password" class="field__error" aria-live="polite">
                            ${kcSanitize(messagesPerField.get('password'))?no_esc}
                        </span>
                    </#if>
                </div>

                <div class="field span-2<#if messagesPerField.existsError('password-confirm')> is-invalid</#if>">
                    <label class="field__label" for="password-confirm">${msg("passwordConfirm")}</label>
                    <div class="input-affix" dir="ltr">
                        <input type="password" id="password-confirm" class="input" name="password-confirm"
                               autocomplete="new-password"
                               aria-invalid="<#if messagesPerField.existsError('password-confirm')>true</#if>" />
                        <button class="input-affix__toggle" type="button" aria-label="${msg('showPassword')}"
                                aria-controls="password-confirm" data-password-toggle
                                data-icon-show="fa fa-eye" data-icon-hide="fa fa-eye-slash"
                                data-label-show="${msg('showPassword')}" data-label-hide="${msg('hidePassword')}">
                            <i class="fa fa-eye" aria-hidden="true"></i>
                        </button>
                    </div>
                    <#if messagesPerField.existsError('password-confirm')>
                        <span id="input-error-password-confirm" class="field__error" aria-live="polite">
                            ${kcSanitize(messagesPerField.get('password-confirm'))?no_esc}
                        </span>
                    </#if>
                </div>
            </div>

            <div class="auth-form__actions">
                <button class="btn btn--primary btn--block btn--lg" type="submit">${msg("doRegister")}</button>
            </div>
        </form>
        <p class="auth-form__link"><a href="${url.loginUrl}">${msg("backToLogin")}</a></p>
        <script type="module" src="${url.resourcesPath}/js/passwordVisibility.js"></script>
    </#if>
</@layout.registrationLayout>
