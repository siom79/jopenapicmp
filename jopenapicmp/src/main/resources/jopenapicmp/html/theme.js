/* applies the theme before the page is rendered, so that it does not flash */
(function () {
	var theme = null;
	try { theme = window.localStorage.getItem("jopenapicmp-theme"); } catch (e) { /* storage is not available for file: URLs in some browsers */ }
	if (theme !== "light" && theme !== "dark" && window.matchMedia) {
		/* only the light theme reaches a contrast of 7:1; without any preference no theme is set,
		   so that a custom stylesheet can choose the default */
		if (window.matchMedia("(prefers-contrast: more)").matches) {
			theme = "light";
		} else if (window.matchMedia("(prefers-color-scheme: dark)").matches) {
			theme = "dark";
		}
	}
	if (theme === "light" || theme === "dark") {
		document.documentElement.setAttribute("data-jopenapicmp-theme", theme);
	}
})();
