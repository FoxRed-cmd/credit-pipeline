<#-- Каркас письма: те же токены дизайн-системы, что и у страниц входа.
     Вёрстка таблицами и инлайновыми стилями — почтовые клиенты не умеют внешний CSS. -->
<#macro emailLayout>
<!DOCTYPE html>
<html lang="${locale.language}" dir="ltr">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="color-scheme" content="light">
    <title>${title!realmName}</title>
</head>
<body style="margin:0;padding:0;background-color:#f3f5f7;">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
       style="width:100%;background-color:#f3f5f7;padding:32px 16px;">
    <tr>
        <td align="center">
            <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
                   style="width:100%;max-width:560px;background-color:#ffffff;border:1px solid #e2e7ec;border-radius:14px;">
                <tr>
                    <td style="padding:24px 32px 0 32px;">
                        <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                            <tr>
                                <td style="padding-right:12px;">
                                    <table role="presentation" cellpadding="0" cellspacing="0" border="0"
                                           style="background-color:#ffffff;border:1px solid #e2e7ec;border-radius:6px;padding:6px;">
                                        <tr>
                                            <td style="padding:0 2px 2px 0;">
                                                <div style="width:10px;height:10px;background-color:#121820;border-radius:1px;font-size:0;line-height:0;">&nbsp;</div>
                                            </td>
                                            <td style="padding:0 0 2px 0;">
                                                <div style="width:10px;height:10px;background-color:#2547e0;border-radius:1px;font-size:0;line-height:0;">&nbsp;</div>
                                            </td>
                                        </tr>
                                        <tr>
                                            <td style="padding:0 2px 0 0;">
                                                <div style="width:10px;height:10px;background-color:#8b9cea;border-radius:1px;font-size:0;line-height:0;">&nbsp;</div>
                                            </td>
                                            <td style="padding:0;">
                                                <div style="width:10px;height:10px;background-color:#121820;border-radius:1px;font-size:0;line-height:0;">&nbsp;</div>
                                            </td>
                                        </tr>
                                    </table>
                                </td>
                                <td style="font-family:'Golos Text','Segoe UI',Helvetica,Arial,sans-serif;font-size:14px;font-weight:600;color:#121820;">
                                    Кредитный конвейер
                                </td>
                            </tr>
                        </table>
                    </td>
                </tr>
                <tr>
                    <td style="padding:24px 32px 32px 32px;font-family:'Golos Text','Segoe UI',Helvetica,Arial,sans-serif;font-size:15px;line-height:1.6;color:#45525f;">
                        <#nested>
                    </td>
                </tr>
                <tr>
                    <td style="padding:16px 32px 24px 32px;border-top:1px solid #e2e7ec;font-family:'Golos Text','Segoe UI',Helvetica,Arial,sans-serif;font-size:12px;line-height:1.5;color:#7c8794;">
                        ${msg("cpEmailFooter", realmName)}
                    </td>
                </tr>
            </table>
        </td>
    </tr>
</table>
</body>
</html>
</#macro>
