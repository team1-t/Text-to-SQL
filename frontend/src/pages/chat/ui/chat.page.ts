import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ChatHeader } from '@widgets/chat-header';

@Component({
  selector: 'app-chat-page',
  imports: [ChatHeader],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: '<app-chat-header />',
  styles: `
    :host {
      display: block;
      min-block-size: 100dvh;
      background: var(--app-canvas);
    }
  `,
})
export class ChatPage {}
