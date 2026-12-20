import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { TuiButton } from '@taiga-ui/core';
import { AuthService } from '@entities/session';

@Component({
  selector: 'app-sign-out-button',
  imports: [TuiButton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button
      tuiButton
      type="button"
      appearance="outline"
      size="m"
      iconStart="@tui.log-out"
      [disabled]="signingOut()"
      (click)="signOut()"
    >
      Выйти
    </button>

    @if (failed()) {
      <span class="error" role="alert">Не удалось выйти. Попробуйте ещё раз.</span>
    }
  `,
  styleUrl: './sign-out-button.css',
})
export class SignOutButton {
  private readonly auth = inject(AuthService);
  protected readonly signingOut = signal(false);
  protected readonly failed = signal(false);

  protected async signOut(): Promise<void> {
    this.signingOut.set(true);
    this.failed.set(false);

    try {
      await this.auth.logout();
    } catch {
      this.failed.set(true);
      this.signingOut.set(false);
    }
  }
}
