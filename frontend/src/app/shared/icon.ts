import { ChangeDetectionStrategy, Component, input } from '@angular/core';

export type IconName =
  | 'logo'
  | 'send'
  | 'user'
  | 'user-plus'
  | 'users'
  | 'logout'
  | 'alert'
  | 'check'
  | 'mail'
  | 'lock'
  | 'at'
  | 'loan'
  | 'calendar'
  | 'file'
  | 'clock'
  | 'arrow-left'
  | 'plus'
  | 'wallet'
  | 'x'
  | 'inbox'
  | 'chevron-left'
  | 'chevron-right'
  | 'shield';

/**
 * Icônes SVG dessinées dans le template : aucune bibliothèque d'icônes ni requête réseau,
 * et seules les icônes réellement utilisées sont présentes dans le code compilé de chaque page.
 */
@Component({
  selector: 'pmb-icon',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true', class: 'pmb-icon' },
  template: `
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      [attr.stroke-width]="name() === 'logo' ? 2.4 : 2"
      stroke-linecap="round"
      stroke-linejoin="round"
    >
      @switch (name()) {
        @case ('logo') {
          <path d="M4 8h15l-4-4" />
          <path d="M20 16H5l4 4" />
        }
        @case ('send') {
          <path d="M22 2 11 13" />
          <path d="M22 2 15 22l-4-9-9-4z" />
        }
        @case ('user') {
          <circle cx="12" cy="8" r="4" />
          <path d="M4 21a8 8 0 0 1 16 0" />
        }
        @case ('user-plus') {
          <circle cx="9" cy="8" r="4" />
          <path d="M1 21a8 8 0 0 1 16 0" />
          <path d="M20 8v6M17 11h6" />
        }
        @case ('users') {
          <circle cx="9" cy="8" r="4" />
          <path d="M1 21a8 8 0 0 1 16 0" />
          <path d="M16 3.5a4 4 0 0 1 0 9M23 21a8 8 0 0 0-5-7.4" />
        }
        @case ('logout') {
          <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
          <path d="m16 17 5-5-5-5" />
          <path d="M21 12H9" />
        }
        @case ('alert') {
          <circle cx="12" cy="12" r="10" />
          <path d="M12 8v4M12 16h.01" />
        }
        @case ('check') {
          <circle cx="12" cy="12" r="10" />
          <path d="m8 12 3 3 5-6" />
        }
        @case ('mail') {
          <rect x="2" y="4" width="20" height="16" rx="2" />
          <path d="m22 6-10 7L2 6" />
        }
        @case ('lock') {
          <rect x="3" y="11" width="18" height="11" rx="2" />
          <path d="M7 11V7a5 5 0 0 1 10 0v4" />
        }
        @case ('at') {
          <circle cx="12" cy="12" r="4" />
          <path d="M16 8v5a3 3 0 0 0 6 0v-1a10 10 0 1 0-4 8" />
        }
        @case ('loan') {
          <path d="M2 17h3l5 3 8-4.5a1.6 1.6 0 0 0-1.6-2.7L12 15" />
          <path d="M5 13h4.5a2 2 0 0 1 0 4H8" />
          <circle cx="16" cy="7" r="4" />
          <path d="M16 5.5v3" />
        }
        @case ('calendar') {
          <rect x="3" y="4" width="18" height="18" rx="2" />
          <path d="M16 2v4M8 2v4M3 10h18" />
        }
        @case ('file') {
          <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
          <path d="M14 2v6h6M8 13h8M8 17h5" />
        }
        @case ('clock') {
          <circle cx="12" cy="12" r="10" />
          <path d="M12 6v6l4 2" />
        }
        @case ('arrow-left') {
          <path d="M19 12H5M12 19l-7-7 7-7" />
        }
        @case ('plus') {
          <path d="M12 5v14M5 12h14" />
        }
        @case ('wallet') {
          <path d="M20 7V5a2 2 0 0 0-2-2H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3v4a1 1 0 0 1-1 1H5a2 2 0 0 1-2-2V5" />
        }
        @case ('x') {
          <path d="M18 6 6 18M6 6l12 12" />
        }
        @case ('inbox') {
          <path d="M22 12h-6l-2 3h-4l-2-3H2" />
          <path d="M5.5 5h13L22 12v6a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-6z" />
        }
        @case ('chevron-left') {
          <path d="m15 18-6-6 6-6" />
        }
        @case ('chevron-right') {
          <path d="m9 18 6-6-6-6" />
        }
        @case ('shield') {
          <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
          <path d="m9 12 2 2 4-4" />
        }
      }
    </svg>
  `,
})
export class Icon {
  readonly name = input.required<IconName>();
}
