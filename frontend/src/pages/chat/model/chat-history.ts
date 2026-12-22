import { HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ChatApiService } from '@entities/chat';
import { Chat, Message } from '@shared/api/generated/backend';
import { EMPTY, Subscription, expand, finalize, map, reduce, throwError } from 'rxjs';
import { chatError } from './chat-error';

@Injectable()
export class ChatHistory {
  private readonly api = inject(ChatApiService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly pendingChanges = new Map<string, Chat | null>();
  private messagesRequest?: Subscription;
  private historyChatId: string | null = null;
  private tailCursor?: string;
  private tailStart = 0;
  private refreshPending = false;

  readonly chats = signal<Chat[]>([]);
  readonly nextChatCursor = signal<string | null>(null);
  readonly messages = signal<Message[]>([]);
  readonly loadingChats = signal(false);
  readonly loadingMessages = signal(false);
  readonly listError = signal('');
  readonly messagesError = signal('');

  loadChats(cursor?: string): void {
    if (this.loadingChats()) return;
    this.pendingChanges.clear();
    this.loadingChats.set(true);
    this.listError.set('');
    this.api.listChats(100, cursor).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => { this.loadingChats.set(false); this.pendingChanges.clear(); }),
    ).subscribe({
      next: page => {
        // Список мог измениться, пока сервер формировал страницу.
        const merged = new Map<string, Chat>();
        const items = cursor ? [...this.chats(), ...page.items] : page.items;
        for (const chat of items) {
          if (!merged.has(chat.id)) merged.set(chat.id, chat);
        }
        const inserted: Chat[] = [];
        for (const [id, chat] of this.pendingChanges) {
          if (chat === null) merged.delete(id);
          else if (merged.has(id)) merged.set(id, chat);
          else inserted.unshift(chat);
        }
        this.chats.set([...inserted, ...merged.values()]);
        this.nextChatCursor.set(page.nextCursor);
      },
      error: error => this.listError.set(chatError('Не удалось загрузить список диалогов', error)),
    });
  }

  upsertChat(chat: Chat): void {
    if (this.loadingChats()) this.pendingChanges.set(chat.id, chat);
    this.chats.update(items => items.some(item => item.id === chat.id)
      ? items.map(item => item.id === chat.id ? chat : item)
      : [chat, ...items]);
  }

  removeChat(chatId: string): void {
    if (this.loadingChats()) this.pendingChanges.set(chatId, null);
    this.chats.update(items => items.filter(item => item.id !== chatId));
  }

  resetMessages(chatId: string | null = null): void {
    this.historyChatId = chatId;
    this.refreshPending = false;
    const request = this.messagesRequest;
    this.messagesRequest = undefined;
    request?.unsubscribe();
    this.messages.set([]);
    this.tailCursor = undefined;
    this.tailStart = 0;
    this.loadingMessages.set(false);
    this.messagesError.set('');
  }

  refreshMessages(chatId: string): void {
    if (this.historyChatId !== chatId) return;
    if (this.messagesRequest) {
      this.refreshPending = true;
      return;
    }
    const request = new Subscription();
    this.messagesRequest = request;
    this.loadingMessages.set(true);
    this.messagesError.set('');

    // API возвращает сообщения от старых к новым. Перечитываем только последнюю
    // ранее загруженную страницу и новые страницы, сохраняя уже известный префикс.
    const items = new Map(this.messages().slice(0, this.tailStart).map(message => [message.id, message]));
    const visited = new Set<string | undefined>();
    const readPage = (cursor?: string) => {
      if (visited.has(cursor)) return throwError(() => new Error('Повторяющийся курсор истории'));
      visited.add(cursor);
      return this.api.listMessages(chatId, 100, cursor).pipe(map(page => ({ page, cursor })));
    };
    const initial = { items, cursor: this.tailCursor, start: items.size };
    request.add(readPage(this.tailCursor).pipe(
      expand(({ page }) => page.nextCursor ? readPage(page.nextCursor) : EMPTY),
      reduce((state, { page, cursor }) => {
        state.cursor = cursor;
        state.start = state.items.size;
        for (const message of page.items) state.items.set(message.id, message);
        return state;
      }, initial),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => {
        if (this.messagesRequest !== request) return;
        this.messagesRequest = undefined;
        this.loadingMessages.set(false);
        if (this.refreshPending && !this.destroyRef.destroyed) {
          this.refreshPending = false;
          this.refreshMessages(chatId);
        }
      }),
    ).subscribe({
      next: state => {
        this.messages.set([...state.items.values()]);
        this.tailCursor = state.cursor;
        this.tailStart = state.start;
      },
      error: error => {
        if (error instanceof HttpErrorResponse && [401, 403, 404].includes(error.status)) {
          // История также может стать недоступной при отзыве прав.
          this.messages.set([]);
          this.tailCursor = undefined;
          this.tailStart = 0;
          this.refreshPending = false;
        }
        this.messagesError.set(chatError('Не удалось загрузить историю', error));
      },
    }));
  }
}
