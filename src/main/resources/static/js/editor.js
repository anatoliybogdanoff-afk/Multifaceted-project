const shell = document.querySelector(".editor-shell");
const csrfToken = document.querySelector('meta[name="_csrf"]').content;
const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;

document.querySelectorAll("form[data-confirm]").forEach(form => {
    form.addEventListener("submit", event => {
        if (!window.confirm(form.dataset.confirm)) event.preventDefault();
    });
});

// For multipart uploads, send CSRF in an HTTP header. This avoids
// relying on the security filter to parse a multipart request body.
document.querySelectorAll('form[enctype="multipart/form-data"]').forEach(form => {
    form.addEventListener("submit", async event => {
        event.preventDefault();
        const button = form.querySelector('button[type="submit"]');
        button.disabled = true;
        try {
            const response = await fetch(form.action, {
                method: "POST",
                headers: { [csrfHeader]: csrfToken },
                body: new FormData(form),
                redirect: "follow"
            });
            if (response.redirected) {
                window.location.href = response.url;
            } else if (!response.ok) {
                alert(response.status === 400 ? await response.text() :
                    "Не удалось сохранить. Проверьте размер изображения и состояние сеанса.");
            } else {
                window.location.reload();
            }
        } catch (error) {
            alert("Ошибка связи с сервером.");
        } finally {
            button.disabled = false;
        }
    });
});

if (shell.dataset.editable === "true") {
    const timer = setInterval(async () => {
        try {
            const response = await fetch(shell.dataset.heartbeat, {
                method: "POST",
                headers: { [csrfHeader]: csrfToken }
            });
            if (response.status !== 204) {
                clearInterval(timer);
                alert("Сеанс редактирования завершён. Откройте редактор снова.");
                window.location.reload();
            }
        } catch (error) {
            // A temporary connection failure does not extend the server-side lease.
        }
    }, 25000);
}
