import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TuiButton, TuiIcon, TuiInput, TuiTextfield } from '@taiga-ui/core';
import { TuiPassword } from '@taiga-ui/kit';
import { AuthLayout } from '@widgets/auth-layout';

@Component({
  selector: 'app-login-page',
  imports: [AuthLayout, TuiButton, TuiIcon, TuiInput, TuiTextfield, TuiPassword],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './login.page.html',
  styleUrl: './login.page.css',
})
export class LoginPage {}
