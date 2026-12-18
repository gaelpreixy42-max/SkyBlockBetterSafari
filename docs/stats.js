/* Live numbers for the site: players online with the mod, and downloads.
 *
 * - Online: a number from the mod's own server (it holds no names, see PRIVACY.md).
 * - Downloads: GitHub's public release counts, plus Modrinth's once MODRINTH_SLUG is filled in.
 *   (CurseForge has no public counter a web page can read, so it is not included.)
 */
(function () {
  var CONFIG = {
    repo: "gaelpreixy42-max/SkyBlockBetterSafari",
    onlineUrl: "https://sbbs-online.gaelpreixy.workers.dev/online",
    MODRINTH_SLUG: "" // the project's slug on Modrinth, e.g. "sbbs"
  };

  function fmt(n) { return Number(n).toLocaleString("en"); }
  function each(sel, fn) { var l = document.querySelectorAll(sel); for (var i = 0; i < l.length; i++) fn(l[i]); }

  // ----- players online, refreshed while the page is open -----
  function refreshOnline() {
    if (document.hidden) return;
    fetch(CONFIG.onlineUrl, { cache: "no-store" })
      .then(function (r) { return r.ok ? r.json() : Promise.reject(); })
      .then(function (j) {
        each("[data-online]", function (el) { el.textContent = fmt(j.online); });
        each("[data-live]", function (el) { el.classList.add("on"); });
      })
      .catch(function () {
        each("[data-online]", function (el) { el.textContent = "–"; });
        each("[data-live]", function (el) { el.classList.remove("on"); });
      });
  }
  refreshOnline();
  setInterval(refreshOnline, 30000);
  document.addEventListener("visibilitychange", refreshOnline);

  // ----- downloads -----
  var ready = fetch("https://api.github.com/repos/" + CONFIG.repo + "/releases?per_page=100")
    .then(function (r) { return r.ok ? r.json() : Promise.reject(); })
    .then(function (releases) {
      var perMc = {}, github = 0;
      releases.forEach(function (rel) {
        (rel.assets || []).forEach(function (a) {
          var m = /\+mc(\d+(?:\.\d+)*)\.jar$/.exec(a.name);
          if (!/\.jar$/.test(a.name)) return;
          github += a.download_count;
          if (m) perMc[m[1]] = (perMc[m[1]] || 0) + a.download_count;
        });
      });
      return { perMc: perMc, github: github };
    })
    .catch(function () { return null; })
    .then(function (gh) {
      if (!CONFIG.MODRINTH_SLUG) return { gh: gh, modrinth: null };
      return fetch("https://api.modrinth.com/v2/project/" + encodeURIComponent(CONFIG.MODRINTH_SLUG))
        .then(function (r) { return r.ok ? r.json() : Promise.reject(); })
        .then(function (p) { return { gh: gh, modrinth: p.downloads }; })
        .catch(function () { return { gh: gh, modrinth: null }; });
    })
    .then(function (d) {
      var total = (d.gh ? d.gh.github : 0) + (d.modrinth || 0);
      var parts = [];
      if (d.gh) parts.push("GitHub " + fmt(d.gh.github));
      if (d.modrinth !== null) parts.push("Modrinth " + fmt(d.modrinth));
      return { perMc: d.gh ? d.gh.perMc : {}, total: d.gh || d.modrinth !== null ? total : null, detail: parts.join(" · ") };
    });

  function fill(s) {
    each("[data-dl-total]", function (el) { el.textContent = s.total === null ? "–" : fmt(s.total); });
    each("[data-dl-detail]", function (el) { el.textContent = s.detail; });
    each("[data-dl]", function (el) {
      var n = s.perMc[el.getAttribute("data-dl")];
      el.textContent = n === undefined ? "–" : fmt(n);
    });
  }
  ready.then(fill);

  window.SbbsStats = { fill: function () { return ready.then(fill); } };
})();
