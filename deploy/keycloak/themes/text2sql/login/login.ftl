<#ftl output_format="HTML">
<#import "text2sql-layout.ftl" as layout>
<#assign invalidCredentials = messagesPerField.existsError('username', 'password')>
<@layout.page title="Вход" script="passwordVisibility.js">
    <h1 id="auth-title" class="has-mobile-copy">
        <span class="desktop-copy">Вход</span>
        <span class="mobile-copy">Корпоративный вход</span>
    </h1>
    <p class="description">Введите логин и пароль рабочей учётной записи.</p>

    <form id="kc-form-login" class="credentials" method="post" action="${url.loginAction}">
        <#if !usernameHidden??>
            <div class="field">
                <label for="username">Логин</label>
                <input id="username" name="username" type="text" autocomplete="username"
                       autocapitalize="none" spellcheck="false" placeholder="Корпоративный логин"
                       value="${(login.username!'')}" required
                       <#if invalidCredentials>aria-invalid="true" aria-describedby="login-error"</#if>>
            </div>
        </#if>

        <div class="field">
            <label for="password">Пароль</label>
            <div class="password-field">
                <input id="password" name="password" type="password" autocomplete="current-password"
                       placeholder="Введите пароль" required
                       <#if invalidCredentials>aria-invalid="true" aria-describedby="login-error"</#if>>
                <button class="password-toggle" type="button" aria-controls="password"
                        aria-label="Показать пароль" data-password-toggle
                        data-icon-show="eye" data-icon-hide="eye-off"
                        data-label-show="Показать пароль" data-label-hide="Скрыть пароль">
                    <span class="eye" aria-hidden="true"></span>
                </button>
            </div>
        </div>

        <#if invalidCredentials>
            <p id="login-error" class="login-message" role="alert">${kcSanitize(messagesPerField.getFirstError('username', 'password'))?no_esc}</p>
        <#elseif message?has_content>
            <p class="login-message" role="status">${kcSanitize(message.summary)?no_esc}</p>
        </#if>

        <#if (auth.selectedCredential)?has_content>
            <input type="hidden" name="credentialId" value="${auth.selectedCredential}">
        </#if>
        <button id="kc-login" class="submit" type="submit">Продолжить</button>
    </form>
</@layout.page>
