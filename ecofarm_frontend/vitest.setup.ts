// Vitest global setup for registering BootstrapVueNext components
import { config } from '@vue/test-utils';
import { BFormInput, BFormSelect, BFormCheckbox, BButton } from 'bootstrap-vue-next';

// Register components globally for all tests
config.global.components = {
  BFormInput,
  BFormSelect,
  BFormCheckbox,
  BButton,
};
