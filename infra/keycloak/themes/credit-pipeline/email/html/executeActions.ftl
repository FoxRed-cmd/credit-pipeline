<#outputformat "plainText">
<#assign requiredActionsText><#if requiredActions??><#list requiredActions><#items as reqActionItem>${msg("requiredAction.${reqActionItem}")}<#sep>, </#sep></#items></#list></#if></#assign>
</#outputformat>

<#import "template.ftl" as layout>
<@layout.emailLayout>
<h1 style="margin:0 0 12px 0;font-size:20px;line-height:1.3;font-weight:700;color:#121820;">
    ${msg("cpEmailActionsTitle")}
</h1>
<p style="margin:0 0 8px 0;">
    ${msg("cpEmailActionsLead", realmName)}
</p>
<p style="margin:0 0 20px 0;font-weight:600;color:#121820;">
    ${requiredActionsText}
</p>
<p style="margin:0 0 20px 0;">
    <a href="${link}"
       style="display:inline-block;padding:12px 20px;border-radius:6px;background-color:#2547e0;color:#ffffff;font-size:15px;font-weight:600;text-decoration:none;">
        ${msg("cpEmailActionsButton")}
    </a>
</p>
<p style="margin:0 0 20px 0;color:#7c8794;font-size:13px;">
    ${msg("cpEmailActionsExpiry", linkExpirationFormatter(linkExpiration))}
</p>
<p style="margin:0;color:#7c8794;font-size:12px;line-height:1.5;">
    ${msg("cpEmailLinkFallback")}<br>
    <a href="${link}" style="color:#2547e0;word-break:break-all;">${link}</a>
</p>
</@layout.emailLayout>
