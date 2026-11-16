<#import "template.ftl" as layout>
<#global authEyebrow = msg("cpEyebrow.error")>
<@layout.registrationLayout displayMessage=false; section>
    <#if section = "header">
        ${kcSanitize(msg("errorTitle"))?no_esc}
    <#elseif section = "form">
        <div id="kc-error-message">
            <p class="instruction">${kcSanitize(message.summary)?no_esc}</p>
            <#if traceId??>
                <p class="instruction" id="traceId">${msg("traceIdSupportMessage", traceId)}</p>
            </#if>
            <div class="auth-form__actions">
                <a class="btn btn--secondary btn--block btn--lg" href="${url.loginUrl}">${msg("backToLogin")}</a>
                <#if client?? && client.baseUrl?has_content>
                    <a class="btn btn--primary btn--block btn--lg" id="backToApplication" href="${client.baseUrl}">${msg("backToApplication")}</a>
                </#if>
            </div>
        </div>
    </#if>
</@layout.registrationLayout>
