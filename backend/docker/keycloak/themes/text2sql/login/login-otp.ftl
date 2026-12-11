<#ftl output_format="HTML">
<#import "text2sql-layout.ftl" as layout>
<#assign invalidCode = messagesPerField.existsError('totp')>
<@layout.page title="Код подтверждения" script="otp.js" variant="verification">
    <h1 id="auth-title">Код подтверждения</h1>
    <p id="auth-description" class="description has-mobile-copy">
        <span class="desktop-copy">Введите 6 цифр из приложения-аутентификатора.</span>
        <span class="mobile-copy">Введите 6 цифр из приложения&#10;для двухфакторной аутентификации.</span>
    </p>

    <form id="kc-otp-login-form" class="verification-form" action="${url.loginAction}" method="post" data-otp-auto-submit>
        <#if otpLogin.userOtpCredentials?size gt 1>
            <fieldset class="otp-authenticators">
                <legend>Приложение-аутентификатор</legend>
                <#list otpLogin.userOtpCredentials as credential>
                    <label>
                        <input type="radio" name="selectedCredentialId" value="${credential.id}"
                               <#if credential.id == otpLogin.selectedCredentialId>checked</#if>>
                        ${credential.userLabel}
                    </label>
                </#list>
            </fieldset>
        </#if>

        <@layout.codeField id="otp" name="otp" invalid=invalidCode autofocus=true label="Одноразовый код"
            describedBy=invalidCode?then("auth-description otp-error", "auth-description") />

        <#if invalidCode>
            <p id="otp-error" class="login-message" role="alert">${kcSanitize(messagesPerField.get('totp'))?no_esc}</p>
        <#elseif message?has_content>
            <p class="login-message" role="status">${kcSanitize(message.summary)?no_esc}</p>
        </#if>

        <a class="other-account" href="${url.loginRestartFlowUrl}">Другой аккаунт</a>
    </form>
</@layout.page>
