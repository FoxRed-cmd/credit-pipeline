<#-- Общий каркас страниц входа: тёмная колонка с рассказом о продукте и карточка
     действия. Повторяет экран входа прототипа (design-system, renderAuth) и
     используется всеми шагами Keycloak, включая служебные страницы. -->
<#macro registrationLayout bodyClass="" displayInfo=false displayMessage=true displayRequiredFields=false>
<!DOCTYPE html>
<html lang="${lang}"<#if realm.internationalizationEnabled> dir="${(locale.rtl)?then('rtl','ltr')}"</#if>>
<head>
    <meta charset="utf-8">
    <meta http-equiv="Content-Type" content="text/html; charset=UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="color-scheme" content="light">
    <title>${title!}</title>
    <link rel="icon" href="data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 32 32'%3E%3Crect width='32' height='32' rx='6' fill='%23ffffff'/%3E%3Crect x='6' y='6' width='9' height='9' rx='1' fill='%23121820'/%3E%3Crect x='17' y='6' width='9' height='9' rx='1' fill='%232547e0'/%3E%3Crect x='6' y='17' width='9' height='9' rx='1' fill='%232547e0' opacity='.55'/%3E%3Crect x='17' y='17' width='9' height='9' rx='1' fill='%23121820'/%3E%3C/svg%3E" />
    <link href="${url.resourcesPath}/css/login.css" rel="stylesheet" />
    <#if scripts??>
        <#list scripts as script>
            <script src="${script}" type="text/javascript"></script>
        </#list>
    </#if>
</head>
<body class="auth-body" data-page-id="login-${pageId}">
<div class="auth">
    <aside class="auth__aside">
        <div class="auth__brand">
            <span class="brand-mark" aria-hidden="true"><span></span><span></span><span></span><span></span></span>
            <span>Кредитный конвейер</span>
        </div>
        <div class="auth__pitch">
            <h1>Заявка проходит путь от анкеты до выдачи</h1>
            <p>Одна система для клиента и банка: автоматический скоринг, прозрачная хронология и ручное решение только там, где действительно нужен человек.</p>
            <div class="auth__steps">
                <div class="auth-step"><span class="auth-step__num">01</span><span><b>Клиент</b> подаёт заявку и загружает пакет документов</span></div>
                <div class="auth-step"><span class="auth-step__num">02</span><span><b>Система</b> проверяет пакет, считает балл и ПДН</span></div>
                <div class="auth-step"><span class="auth-step__num">03</span><span><b>Специалист</b> разбирает исключения и подтверждает решение</span></div>
            </div>
        </div>
        <div class="auth__foot">Демонстрационный стенд · данные вымышлены</div>
    </aside>
    <main class="auth__main">
        <div class="auth__main-inner">
            <div class="auth__brand auth__brand--mobile">
                <span class="brand-mark" aria-hidden="true"><span></span><span></span><span></span><span></span></span>
                <span>Кредитный конвейер</span>
            </div>
            <div class="auth-card">
                <div class="auth-card__meta">
                    <#if (authEyebrow!"")?has_content>
                        <span class="eyebrow">${authEyebrow}</span>
                    <#else>
                        <span></span>
                    </#if>
                    <#if realm.internationalizationEnabled && locale.supported?size gt 1>
                        <div class="auth-locale">
                            <#list locale.supported as l>
                                <a class="auth-locale__item<#if l.languageTag == locale.current> is-current</#if>"
                                   href="${l.url}" hreflang="${l.languageTag}" aria-label="${l.label}">${l.languageTag?upper_case}</a>
                            </#list>
                        </div>
                    </#if>
                </div>
                <h1 id="kc-page-title" class="auth-card__title"><#nested "header"></h1>
                <#if (authSubtitle!"")?has_content>
                    <p class="auth-card__sub">${authSubtitle}</p>
                </#if>

                <#if displayMessage && message?has_content && (message.type != 'warning' || !isAppInitiatedAction??)>
                    <#assign alertClass = "notice notice--info">
                    <#if message.type = 'error'>
                        <#assign alertClass = "notice notice--danger">
                    <#elseif message.type = 'warning'>
                        <#assign alertClass = "notice notice--warn">
                    <#elseif message.type = 'success'>
                        <#assign alertClass = "notice notice--ok">
                    </#if>
                    <div class="${alertClass}" role="<#if message.type = 'error'>alert<#else>status</#if>">
                        <span>${kcSanitize(message.summary)?no_esc}</span>
                    </div>
                </#if>

                <#nested "form">

                <#if displayInfo>
                    <div id="kc-info" class="auth-note">
                        <#nested "info">
                    </div>
                </#if>
            </div>
        </div>
    </main>
</div>
</body>
</html>
</#macro>
