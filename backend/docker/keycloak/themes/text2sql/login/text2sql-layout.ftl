<#ftl output_format="HTML">
<#macro page title script variant="login">
<!doctype html>
<html lang="ru">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${title} · Text2SQL</title>
    <link rel="stylesheet" href="${url.resourcesPath}/css/theme.css">
    <link rel="stylesheet" href="${url.resourcesPath}/css/auth-layout.css">
    <link rel="stylesheet" href="${url.resourcesPath}/css/login.css">
    <#if variant == "login">
        <link rel="stylesheet" href="${url.resourcesPath}/css/auth-credentials.css">
    <#else>
        <link rel="stylesheet" href="${url.resourcesPath}/css/otp.css">
    </#if>
    <#if variant == "enrollment">
        <link rel="stylesheet" href="${url.resourcesPath}/css/otp-enrollment.css">
    </#if>
    <script type="module" src="${url.resourcesPath}/js/${script}"></script>
</head>
<body class="auth-layout keycloak-login ${variant}">
    <header class="header">
        <div class="app-brand">
            <span class="app-brand-mark" aria-hidden="true"></span>
            <span>Text2SQL</span>
        </div>
        <#if variant == "verification">
            <a class="otp-close" href="${url.loginRestartFlowUrl}" aria-label="Закрыть подтверждение"><span aria-hidden="true"></span></a>
        <#elseif variant == "login">
            <a class="cancel" href="${url.loginRestartFlowUrl}">Отменить</a>
        </#if>
    </header>

    <main class="main">
        <section class="card" aria-labelledby="auth-title">
            <#nested>
        </section>
    </main>
</body>
</html>
</#macro>

<#macro codeField id name describedBy invalid=false digits=6 autofocus=false label="">
    <div class="otp-field">
        <input id="${id}" name="${name}" type="text" inputmode="numeric" autocomplete="one-time-code"
               pattern="[0-9]{${digits?c}}" maxlength="${digits?c}" required dir="ltr" data-otp-input
               aria-describedby="${describedBy}"
               <#if label?has_content>aria-label="${label}"</#if>
               <#if invalid>aria-invalid="true"</#if>
               <#if autofocus>autofocus</#if>>
        <div class="otp-digits" aria-hidden="true">
            <#list 1..digits as digit><span></span></#list>
        </div>
    </div>
</#macro>
