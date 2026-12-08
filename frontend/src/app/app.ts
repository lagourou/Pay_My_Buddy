import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';

import { ToastService } from './core/toast.service';
import { Icon } from './shared/icon';

/** Racine : la page courante + les messages de confirmation. */
@Component({
  selector: 'pmb-root',
  imports: [RouterOutlet, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <router-outlet />
    <div class="pmb-toasts" aria-live="polite">
      @for (toast of toasts.toasts(); track toast.id) {
        <div class="pmb-toast" [class.pmb-toast-error]="toast.kind === 'error'" role="status">
          <pmb-icon [name]="toast.kind === 'error' ? 'alert' : 'check'" />
          <span>{{ toast.text }}</span>
          <button type="button" class="pmb-toast-close" (click)="toasts.dismiss(toast.id)" aria-label="Fermer">
            <pmb-icon name="x" />
          </button>
        </div>
      }
    </div>
  `,
})
export class App {
  protected readonly toasts = inject(ToastService);
}
