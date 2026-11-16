<#import "template.ftl" as layout>
<#global authEyebrow = msg("cpEyebrow.resetPassword")>
<#global authSubtitle = msg("cpResetSubtitle")>
<@layout.registrationLayout displayInfo=true displayMessage=!messagesPerField.existsError('username'); section>
    <#if section = "header">
        ${msg("emailForgotTitle")}
    <#elseif section = "form">
        <form id="kc-reset-password-form" class="auth-form" action="${url.loginAction}" method="post"
              onsubmit="var b = this.querySelector('[type=submit]'); if (b) { b.disabled = true; } return true;">
            <div class="field<#if messagesPerField.existsError('username')> is-invalid</#if>">
                <label class="field__label" for="username">${msg("email")}</label>
                <input type="text" id="username" name="username" class="input" autofocus
                       value="${(auth.attemptedUsername!'')}" dir="ltr" autocomplete="username"
                       aria-invalid="<#if messagesPerField.existsError('username')>true</#if>" />
                <#if messagesPerField.existsError('username')>
                    <span id="input-error-username" class="field__error" aria-live="polite">
                        ${kcSanitize(messagesPerField.get('username'))?no_esc}
                    </span>
                </#if>
            </div>
            <div class="auth-form__actions">
                <button class="btn btn--primary btn--block btn--lg" type="submit">${msg("doSubmit")}</button>
            </div>
        </form>
        <p class="auth-form__link"><a href="${url.loginUrl}">${msg("backToLogin")}</a></p>
    <#elseif section = "info">
        ${msg("emailInstruction")}
    </#if>
</@layout.registrationLayout>
