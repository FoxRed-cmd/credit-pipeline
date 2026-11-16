<#import "template.ftl" as layout>
<@layout.emailLayout>
<h1 style="margin:0 0 12px 0;font-size:20px;line-height:1.3;font-weight:700;color:#121820;">
    ${msg("cpEmailPasswordResetTitle")}
</h1>
<p style="margin:0 0 20px 0;">
    ${msg("cpEmailPasswordResetLead", realmName)}
</p>
<p style="margin:0 0 20px 0;">
    <a href="${link}"
       style="display:inline-block;padding:12px 20px;border-radius:6px;background-color:#2547e0;color:#ffffff;font-size:15px;font-weight:600;text-decoration:none;">
        ${msg("cpEmailPasswordResetButton")}
    </a>
</p>
<p style="margin:0 0 20px 0;color:#7c8794;font-size:13px;">
    ${msg("cpEmailPasswordResetExpiry", linkExpirationFormatter(linkExpiration))}
</p>
<p style="margin:0;color:#7c8794;font-size:12px;line-height:1.5;">
    ${msg("cpEmailLinkFallback")}<br>
    <a href="${link}" style="color:#2547e0;word-break:break-all;">${link}</a>
</p>
</@layout.emailLayout>
