import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ChatHeader } from '@widgets/chat-header';
import { Chat } from './chat.component';

@Component({
  selector: 'app-chat-page',
  imports: [ChatHeader, Chat],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-chat-header />
    <app-chat />
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      min-block-size: 100dvh;
      background: var(--app-canvas);
    }
  `,
})
export class ChatPage {}
