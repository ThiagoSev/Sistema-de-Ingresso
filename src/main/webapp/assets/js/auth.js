const cpf = document.querySelector("#cpf");
const senha = document.querySelector("#senha");
const confirmarSenha = document.querySelector("#confirmarSenha");

cpf?.addEventListener("input", () => {
    const digitos = cpf.value.replace(/\D/g, "").slice(0, 11);
    cpf.value = digitos
        .replace(/^(\d{3})(\d)/, "$1.$2")
        .replace(/^(\d{3})\.(\d{3})(\d)/, "$1.$2.$3")
        .replace(/(\d{3})\.(\d{3})\.(\d{3})(\d{1,2})$/, "$1.$2.$3-$4");
});

function conferirSenhas() {
    if (confirmarSenha) {
        confirmarSenha.setCustomValidity(confirmarSenha.value && confirmarSenha.value !== senha.value
            ? "As senhas não coincidem." : "");
    }
}

senha?.addEventListener("input", conferirSenhas);
confirmarSenha?.addEventListener("input", conferirSenhas);
