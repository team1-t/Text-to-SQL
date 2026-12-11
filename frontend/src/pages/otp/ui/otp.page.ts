import { ChangeDetectionStrategy, Component } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { TuiAutoFocus } from '@taiga-ui/cdk';
import { TuiButton } from '@taiga-ui/core';
import { TuiInputPin } from '@taiga-ui/kit';
import { AuthLayout } from '@widgets/auth-layout';

@Component({
  selector: 'app-otp-page',
  imports: [AuthLayout, ReactiveFormsModule, TuiAutoFocus, TuiButton, TuiInputPin],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './otp.page.html',
  styleUrl: './otp.page.css',
})
export class OtpPage {
  protected readonly code = new FormControl('', { nonNullable: true });
}
