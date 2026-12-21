import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ChatApiService } from '@entities/chat';
import { Chat as ChatDto, ClarificationAnswer, Interpretation } from '@shared/api/generated/backend';
import { Observable, Subscription, finalize, switchMap, tap } from 'rxjs';
import { chatError } from './chat-error';
import { ChatHistory } from './chat-history';
import { ChatResultModel } from './chat-result';
import { IdempotencyKeys } from './idempotency';
import { RunMonitor } from './run-monitor';

@Injectable()
export class ChatSession {
  private readonly chatService = inject(ChatApiService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly history = inject(ChatHistory);
  private readonly monitor = inject(RunMonitor);
  private readonly result = inject(ChatResultModel);
  private readonly keys = new IdempotencyKeys();
  private openRequest?: Subscription;

  question = '';
  clarificationText = '';
  renameTitle = '';
  readonly activeChatId = signal<string | null>(null);
  readonly activeChat = computed(() => this.history.chats().find(chat => chat.id === this.activeChatId()));
  readonly interpretation = signal<{ runId: string; interpretation: Interpretation } | null>(null);
  readonly error = signal('');
  readonly busy = signal(false);
  readonly operation = signal(false);
  readonly loadingChat = signal(false);

  constructor() {
    this.history.loadChats();
  }

  newDialog(): void {
    if (this.busy() || this.operation()) return;
    this.resetView();
  }

  openChat(chatId: string): void {
    if (this.busy() || this.operation()) return;
    this.resetView();
    this.activeChatId.set(chatId);
    this.history.resetMessages(chatId);
    this.history.refreshMessages(chatId);
    this.loadingChat.set(true);
    this.openRequest = this.chatService.getChat(chatId).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loadingChat.set(false)),
    ).subscribe({
      next: chat => {
        this.history.upsertChat(chat);
        if (chat.activeRunId) this.watchRun(chat.activeRunId, chatId);
      },
      error: error => this.showError('Не удалось открыть диалог', error),
    });
  }

  sendQuestion(): void {
    const text = this.question.trim();
    if (!text || text.length > 2000 || this.loadingChat() || this.busy() || this.operation() || this.monitor.inProgress()) return;
    this.error.set('');
    this.busy.set(true);

    const chat$: Observable<ChatDto> = this.activeChatId()
      ? this.chatService.getChat(this.activeChatId()!)
      : this.chatService.createChat().pipe(tap(chat => {
        this.activeChatId.set(chat.id);
        this.history.upsertChat(chat);
        this.history.resetMessages(chat.id);
      }));

    chat$.pipe(
      switchMap(chat => {
        const operationId = `question:${chat.id}\n${text}`;
        const key = this.keys.get(operationId);
        return this.chatService.askQuestion(chat.id, text, key).pipe(
          tap(accepted => {
            this.keys.complete(operationId);
            this.question = '';
            this.history.refreshMessages(chat.id);
            this.watchRun(accepted.runId, chat.id);
          }),
        );
      }),
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy.set(false)),
    ).subscribe({ error: error => this.showError('Не удалось отправить вопрос', error) });
  }

  answerClarification(answer: ClarificationAnswer): void {
    const run = this.monitor.run();
    const chatId = this.activeChatId();
    if (!run || !chatId || run.status !== 'AWAITING_CLARIFICATION' || this.operation()) return;
    if (!answer.optionId && (!answer.text?.trim() || answer.text.length > 500)) return;
    this.operation.set(true);
    this.chatService.answerClarification(run.id, answer).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: accepted => {
        this.clarificationText = '';
        this.error.set('');
        this.history.refreshMessages(chatId);
        this.watchRun(accepted.runId, chatId);
      },
      error: error => this.showError('Не удалось отправить уточнение', error),
    });
  }

  cancelRun(): void {
    const run = this.monitor.run();
    if (!run || this.operation() || !this.monitor.inProgress()) return;
    this.operation.set(true);
    this.chatService.cancelRun(run.id).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: () => this.error.set('Запрос на отмену отправлен. Ожидаем подтверждения.'),
      error: error => this.showError('Не удалось отменить обработку', error),
    });
  }

  retryRunStatus(): void {
    const runId = this.monitor.runId();
    const chatId = this.activeChatId();
    if (runId && chatId) this.watchRun(runId, chatId);
  }

  rerun(runId: string): void {
    const chatId = this.activeChatId();
    if (!chatId || this.busy() || this.operation() || this.loadingChat() || this.monitor.inProgress()) return;
    const operationId = `rerun:${runId}`;
    const key = this.keys.get(operationId);
    this.operation.set(true);
    this.chatService.rerunQuery(runId, key).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: accepted => {
        this.keys.complete(operationId);
        this.error.set('');
        this.history.refreshMessages(chatId);
        this.watchRun(accepted.runId, chatId);
      },
      error: error => this.showError('Не удалось повторить запрос', error),
    });
  }

  editInterpretation(runId: string, interpretation: Interpretation): void {
    this.interpretation.set({ runId, interpretation });
    this.error.set('');
  }

  closeInterpretation(): void {
    this.interpretation.set(null);
  }

  refineRun(interpretation: Interpretation): void {
    const runId = this.interpretation()?.runId;
    const chatId = this.activeChatId();
    if (!runId || !chatId || this.busy() || this.operation() || this.monitor.inProgress()) return;
    const operationId = `refine:${runId}\n${JSON.stringify(interpretation)}`;
    const key = this.keys.get(operationId);
    this.operation.set(true);
    this.chatService.refineRun(runId, key, { interpretation }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: accepted => {
        this.keys.complete(operationId);
        this.closeInterpretation();
        this.error.set('');
        this.history.refreshMessages(chatId);
        this.watchRun(accepted.runId, chatId);
      },
      error: error => this.showError('Не удалось изменить параметры и повторить запрос', error),
    });
  }

  renameChat(): void {
    const chatId = this.activeChatId();
    const title = this.renameTitle.trim();
    if (!chatId || !title || title.length > 120 || this.busy() || this.operation()) return;
    this.operation.set(true);
    this.chatService.renameChat(chatId, title).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: chat => {
        this.history.upsertChat(chat);
        this.renameTitle = '';
        this.error.set('');
      },
      error: error => this.showError('Не удалось переименовать диалог', error),
    });
  }

  deleteChat(): void {
    const chatId = this.activeChatId();
    if (!chatId || this.busy() || this.operation() || !window.confirm('Удалить этот диалог?')) return;
    this.operation.set(true);
    this.chatService.deleteChat(chatId).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.operation.set(false)),
    ).subscribe({
      next: () => {
        this.history.removeChat(chatId);
        this.resetView();
      },
      error: error => this.showError('Не удалось удалить диалог', error),
    });
  }

  private resetView(): void {
    this.openRequest?.unsubscribe();
    this.openRequest = undefined;
    this.history.resetMessages();
    this.monitor.reset();
    this.result.reset();
    this.activeChatId.set(null);
    this.loadingChat.set(false);
    this.question = '';
    this.renameTitle = '';
    this.clarificationText = '';
    this.closeInterpretation();
    this.error.set('');
  }

  private watchRun(runId: string, chatId: string): void {
    this.monitor.watch(runId, () => this.history.refreshMessages(chatId));
  }

  private showError(message: string, error: unknown): void {
    this.error.set(chatError(message, error));
  }
}
