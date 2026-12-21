import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TuiButton, TuiIcon } from '@taiga-ui/core';
import { ChatHistory } from '../model/chat-history';
import { ChatResultModel } from '../model/chat-result';
import { ChatSession } from '../model/chat-session';
import { RunMonitor } from '../model/run-monitor';
import { ChatResultComponent } from './chat-result/chat-result.component';
import { InterpretationEditorComponent } from './interpretation-editor/interpretation-editor.component';

@Component({
  selector: 'app-chat',
  imports: [TuiButton, TuiIcon, FormsModule, ChatResultComponent, InterpretationEditorComponent],
  providers: [ChatHistory, RunMonitor, ChatResultModel, ChatSession],
  templateUrl: './chat.component.html',
  styleUrl: './chat.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Chat {
  readonly session = inject(ChatSession);
  readonly history = inject(ChatHistory);
  readonly monitor = inject(RunMonitor);
  readonly result = inject(ChatResultModel);
}
