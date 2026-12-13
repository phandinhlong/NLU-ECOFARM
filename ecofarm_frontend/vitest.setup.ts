// Vitest global setup for registering app-wide components
import { config } from '@vue/test-utils';
import { BFormInput, BFormSelect, BFormCheckbox, BButton } from 'bootstrap-vue-next';
import { FontAwesomeIcon } from '@fortawesome/vue-fontawesome';
import '@/plugins/fontawesome';

// Mirror main.ts: BootstrapVueNext + FontAwesomeIcon are registered globally.
config.global.components = {
  BFormInput,
  BFormSelect,
  BFormCheckbox,
  BButton,
  FontAwesomeIcon,
};
