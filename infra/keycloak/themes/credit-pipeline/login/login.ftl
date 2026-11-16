<#import "template.ftl" as layout>
<#global authEyebrow = msg("cpEyebrow.login")>
<#global authSubtitle = msg("cpLoginSubtitle")>
<@layout.registrationLayout displayMessage=!messagesPerField.existsError('username','password') displayInfo=realm.password && realm.registrationAllowed && !registrationDisabled??; section>
    <#if section = "header">
        ${msg("loginAccountTitle")}
    <#elseif section = "form">
        <#if realm.password>
            <form id="kc-form-login" class="auth-form" action="${url.loginAction}" method="post"
                  onsubmit="var b = this.querySelector('[type=submit]'); if (b) { b.disabled = true; } return true;">
                <#if !usernameHidden??>
                    <div class="field<#if messagesPerField.existsError('username','password')> is-invalid</#if>">
                        <label class="field__label" for="username">${msg("email")}</label>
                        <input tabindex="2" id="username" class="input" name="username"
                               value="${(login.username!'')}" type="text" autofocus
                               autocomplete="username" dir="ltr"
                               aria-invalid="<#if messagesPerField.existsError('username','password')>true</#if>" />
                        <#if messagesPerField.existsError('username','password')>
                            <span id="input-error" class="field__error" aria-live="polite">
                                ${kcSanitize(messagesPerField.getFirstError('username','password'))?no_esc}
                            </span>
                        </#if>
                    </div>
                </#if>

                <div class="field<#if messagesPerField.existsError('username','password')> is-invalid</#if>">
                    <div class="field__row">
                        <label class="field__label" for="password">${msg("password")}</label>
                        <#if realm.resetPasswordAllowed>
                            <a tabindex="6" class="field__link" href="${url.loginResetCredentialsUrl}">${msg("doForgotPassword")}</a>
                        </#if>
                    </div>
                    <div class="input-affix" dir="ltr">
                        <input tabindex="3" id="password" class="input" name="password" type="password"
                               autocomplete="current-password"
                               aria-invalid="<#if messagesPerField.existsError('username','password')>true</#if>" />
                        <button class="input-affix__toggle" type="button" aria-label="${msg('showPassword')}"
                                aria-controls="password" data-password-toggle tabindex="4"
                                data-icon-show="fa fa-eye" data-icon-hide="fa fa-eye-slash"
                                data-label-show="${msg('showPassword')}" data-label-hide="${msg('hidePassword')}">
                            <i class="fa fa-eye" aria-hidden="true"></i>
                        </button>
                    </div>
                    <#if usernameHidden?? && messagesPerField.existsError('username','password')>
                        <span id="input-error-password" class="field__error" aria-live="polite">
                            ${kcSanitize(messagesPerField.getFirstError('username','password'))?no_esc}
                        </span>
                    </#if>
                </div>

                <#if realm.rememberMe && !usernameHidden??>
                    <div class="checkbox">
                        <label>
                            <#if login.rememberMe??>
                                <input tabindex="5" id="rememberMe" name="rememberMe" type="checkbox" checked>
                            <#else>
                                <input tabindex="5" id="rememberMe" name="rememberMe" type="checkbox">
                            </#if>
                            <span>${msg("rememberMe")}</span>
                        </label>
                    </div>
                </#if>

                <div class="auth-form__actions">
                    <input type="hidden" id="id-hidden-input" name="credentialId"
                           <#if auth.selectedCredential?has_content>value="${auth.selectedCredential}"</#if> />
                    <button tabindex="7" class="btn btn--primary btn--block btn--lg" name="login" id="kc-login" type="submit">
                        ${msg("doLogIn")}
                    </button>
                </div>
            </form>
            <script type="module" src="${url.resourcesPath}/js/passwordVisibility.js"></script>
        </#if>
    <#elseif section = "info">
        <#if realm.password && realm.registrationAllowed && !registrationDisabled??>
            <span id="kc-registration">${msg("noAccount")}
                <a tabindex="8" href="${url.registrationUrl}">${msg("doRegister")}</a></span>
        </#if>
    </#if>
</@layout.registrationLayout>
