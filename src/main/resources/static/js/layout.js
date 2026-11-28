const drawer = document.getElementById("drawer");
const openButton = document.querySelector("[data-drawer-open]");

if (drawer && openButton) {
    openButton.addEventListener("click", function () {
        drawer.showModal();
        openButton.setAttribute("aria-expanded", "true");
    });

    drawer.querySelector("[data-drawer-close]").addEventListener("click", function () {
        drawer.close();
    });

    // 메뉴 바깥의 어두운 영역을 누르면 닫는다
    drawer.addEventListener("click", function (event) {
        if (event.target === drawer) {
            drawer.close();
        }
    });

    // Esc 키로 닫힌 경우도 포함해 버튼 상태를 되돌린다
    drawer.addEventListener("close", function () {
        openButton.setAttribute("aria-expanded", "false");
    });
}