const input = document.querySelector('[data-otp-input]');
const field = input.closest('.otp-field');
const cells = Array.from(field.querySelectorAll('.otp-digits span'));

function renderDigits() {
  const digits = input.value.replace(/\D/g, '');
  if (digits !== input.value) {
    const caret = input.value.slice(0, input.selectionStart).replace(/\D/g, '').length;
    input.value = digits;
    input.setSelectionRange(caret, caret);
  }

  const activeCell = document.activeElement === input
    ? Math.min(input.selectionStart, cells.length - 1)
    : -1;

  cells.forEach((cell, index) => {
    cell.textContent = digits[index] ?? '';
    cell.classList.toggle('active', index === activeCell);
  });
}

field.classList.add('segmented');
for (const event of ['input', 'focus', 'blur', 'click', 'select', 'keyup']) {
  input.addEventListener(event, renderDigits);
}
renderDigits();

const form = input.form;
if (form.matches('[data-otp-auto-submit]')) {
  input.addEventListener('input', () => {
    if (!input.readOnly && input.value.length === cells.length) {
      form.requestSubmit();
    }
  });

  form.addEventListener('submit', (event) => {
    if (input.readOnly) {
      event.preventDefault();
    } else {
      input.readOnly = true;
    }
  });
}
