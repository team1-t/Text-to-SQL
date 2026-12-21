import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ChatHeader } from '@widgets/chat-header';
import { Chat } from '@pages/chat/ui/index';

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
