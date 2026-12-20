<#ftl output_format="HTML">
<#import "text2sql-layout.ftl" as layout>
<#assign manual = (mode!"") == "manual">
<#assign invalidCode = messagesPerField.existsError('totp')>
<#assign invalidLabel = messagesPerField.existsError('userLabel')>

<@layout.page title="Настройка двухфакторного входа" script="otp.js" variant="enrollment">
    <h1 id="auth-title">Настройка двухфакторного входа</h1>

    <#if message?has_content && !invalidCode && !invalidLabel && message.summary != msg("configureTotpMessage")>
        <p class="login-message" role="<#if message.type == 'error'>alert<#else>status</#if>">${kcSanitize(message.summary)?no_esc}</p>
    </#if>

    <#if manual>
        <section class="enrollment-method manual" aria-labelledby="manual-title">
            <h2 id="manual-title">Введите ключ вручную</h2>
            <p>Добавьте аккаунт Text2SQL в приложении-аутентификаторе и введите этот ключ.</p>
            <code id="kc-totp-secret-key" class="enrollment-key" dir="ltr">${totp.totpSecretEncoded}</code>

            <dl class="enrollment-parameters">
                <div><dt>Тип</dt><dd><#if totp.policy.type == "totp">По времени<#else>По счётчику</#if></dd></div>
                <div><dt>Алгоритм</dt><dd>${totp.policy.getAlgorithmKey()}</dd></div>
                <div><dt>Длина кода</dt><dd>${totp.policy.digits?c}</dd></div>
                <#if totp.policy.type == "totp">
                    <div><dt>Интервал</dt><dd>${totp.policy.period?c} сек.</dd></div>
                <#else>
                    <div><dt>Начальный счётчик</dt><dd>${totp.policy.initialCounter?c}</dd></div>
                </#if>
            </dl>
            <a class="enrollment-link" href="${totp.qrUrl}" id="mode-barcode">Вернуться к QR-коду</a>
        </section>
    <#else>
        <section class="enrollment-method" aria-labelledby="qr-title">
            <div class="enrollment-qr">
                <img id="kc-totp-secret-qr-code" src="data:image/png;base64,${totp.totpSecretQrCode}"
                     width="160" height="160" alt="QR-код для привязки приложения-аутентификатора">
            </div>
            <div class="enrollment-instructions">
                <h2 id="qr-title">Отсканируйте QR-код</h2>
                <p>Откройте приложение-аутентификатор и добавьте Text2SQL.</p>
                <#if totp.supportedApplications?has_content>
                    <p class="enrollment-apps">Подойдут <#list totp.supportedApplications as app>${msg(app)}<#sep>, </#sep></#list>.</p>
                </#if>
                <a class="enrollment-link" href="${totp.manualUrl}" id="mode-manual">Ввести ключ вручную</a>
            </div>
        </section>
    </#if>

    <form id="kc-totp-settings-form" class="enrollment-form" method="post" action="${url.loginAction}">
        <div class="enrollment-field">
            <label for="totp">Код из приложения</label>
            <p id="enrollment-code-hint" class="field-hint">Введите текущий код, чтобы подтвердить привязку.</p>
            <@layout.codeField id="totp" name="totp" digits=totp.policy.digits invalid=invalidCode
                describedBy=invalidCode?then("enrollment-code-hint enrollment-code-error", "enrollment-code-hint") />
            <#if invalidCode>
                <p id="enrollment-code-error" class="login-message" role="alert">${kcSanitize(messagesPerField.get('totp'))?no_esc}</p>
            </#if>
        </div>

        <input type="hidden" id="totpSecret" name="totpSecret" value="${totp.totpSecret}">
        <#if mode??><input type="hidden" name="mode" value="${mode}"></#if>

        <input type="hidden" name="userLabel"
               value="Text2SQL<#if totp.otpCredentials?has_content> · ${.now?string('yyyyMMdd-HHmmssSSS')}</#if>">
        <#if invalidLabel>
            <p class="login-message" role="alert">${kcSanitize(messagesPerField.get('userLabel'))?no_esc}</p>
        </#if>

        <label class="enrollment-checkbox" for="logout-sessions">
            <input id="logout-sessions" name="logout-sessions" type="checkbox" value="on">
            Выйти из аккаунта на других устройствах
        </label>

        <button id="saveTOTPBtn" class="submit" type="submit">Подключить</button>
        <#if isAppInitiatedAction??>
            <button id="cancelTOTPBtn" class="enrollment-cancel" type="submit" name="cancel-aia" value="true" formnovalidate>Отменить</button>
        </#if>
    </form>
</@layout.page>
