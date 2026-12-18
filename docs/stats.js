/* Live numbers for the site: players online with the mod, and downloads.
 *
 * - Online: a number from the mod's own server (it holds no names, see PRIVACY.md).
 * - Downloads: GitHub's release counts, plus CurseForge's (through api.cfwidget.com, a public mirror
 *   of its API, since CurseForge needs a secret key) and Modrinth's (once the project is public).
 *   A platform that cannot be read is left out of the total, not counted as zero.
 */
(function () {
  var CONFIG = {
    repo: "gaelpreixy42-max/SkyBlockBetterSafari",
    onlineUrl: "https://sbbs-online.gaelpreixy.workers.dev/online",
    MODRINTH_SLUG: "skyblock-better-safari", // counted as soon as the project is public
    CURSEFORGE_ID: 1850966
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
  function json(url) { return fetch(url).then(function (r) { return r.ok ? r.json() : Promise.reject(); }); }
  var none = function () { return null; };

  // GitHub: every release, counted per Minecraft version.
  var github = json("https://api.github.com/repos/" + CONFIG.repo + "/releases?per_page=100")
    .then(function (releases) {
      var perMc = {}, total = 0;
      releases.forEach(function (rel) {
        (rel.assets || []).forEach(function (a) {
          if (!/\.jar$/.test(a.name)) return;
          var m = /\+mc(\d+(?:\.\d+)*)\.jar$/.exec(a.name);
          total += a.download_count;
          if (m) perMc[m[1]] = (perMc[m[1]] || 0) + a.download_count;
        });
      });
      return { total: total, perMc: perMc };
    }).catch(none);

  // Modrinth: the project page count (not readable while the project is still under review).
  var modrinth = !CONFIG.MODRINTH_SLUG ? Promise.resolve(null)
    : json("https://api.modrinth.com/v2/project/" + encodeURIComponent(CONFIG.MODRINTH_SLUG))
        .then(function (p) { return p.downloads; }).catch(none);

  // CurseForge: no public counter without a secret key, so a community mirror of its API is used.
  var curseforge = !CONFIG.CURSEFORGE_ID ? Promise.resolve(null)
    : json("https://api.cfwidget.com/" + CONFIG.CURSEFORGE_ID)
        .then(function (p) { return p.downloads && typeof p.downloads.total === "number" ? p.downloads.total : null; }).catch(none);

  var ready = Promise.all([github, curseforge, modrinth]).then(function (r) {
    var gh = r[0], cf = r[1], mr = r[2];
    var parts = [], total = 0, any = false;
    [["GitHub", gh && gh.total], ["CurseForge", cf], ["Modrinth", mr]].forEach(function (p) {
      if (typeof p[1] === "number") { parts.push(p[0] + " " + fmt(p[1])); total += p[1]; any = true; }
    });
    return { perMc: gh ? gh.perMc : {}, total: any ? total : null, detail: parts.join(" \u00b7 ") };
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
