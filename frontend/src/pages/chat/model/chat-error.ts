import { HttpErrorResponse } from '@angular/common/http';

export function chatError(message: string, error: unknown): string {
  console.error(message, error);
  if (error instanceof HttpErrorResponse) {
    if (error.status === 401) return `${message}. Необходима авторизация.`;
    if (error.status === 403) return `${message}. Доступ запрещён.`;
    if (error.status === 409 && error.error?.code === 'RESULT_EXPIRED') {
      return `${message}. Результат устарел. Повторите запрос.`;
    }
    if (error.status === 501) return `${message}. Этот метод ещё не реализован на бэкенде (501).`;
    if (error.status === 0) return `${message}. Проверьте запуск бэкенда и прокси.`;
  }
  return message;
}
