package dev.sbbs.update;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Before the game and the rest of the mod load, asks GitHub whether a newer release exists and,
 * if so, installs it in place of this jar.
 *
 * <p>Only the mod's own repository is asked, over HTTPS, and nothing about the player is sent. The
 * jar that is downloaded must have the exact name the release should have for this game version,
 * the size and (when GitHub states one) the SHA-256 that the release lists, and must declare itself
 * as this mod at the announced version. Nothing is replaced unless all of that holds; any failure
 * leaves the game starting as usual. Turn it off with "Update on launch" in the Advanced settings.
 *
 * <p>A running jar cannot be deleted on Windows, so the swap is done by a small process that waits
 * for the game to close and then starts the game again with the same options and arguments. If the
 * start command cannot be worked out, the game just closes and has to be started by hand.
 */
public final class PreLaunchUpdate implements PreLaunchEntrypoint {

	private static final String MOD_ID = "sbbs";
	private static final String REPOSITORY = "gaelpreixy42-max/SkyBlockBetterSafari";
	private static final long MAX_BYTES = 40L << 20;
	/** Main classes that need nothing from a launcher once started. */
	private static final java.util.Set<String> DIRECT_STARTS = java.util.Set.of(
		"net.fabricmc.loader.impl.launch.knot.KnotClient", "net.minecraft.client.main.Main");
	private static final Pattern VERSION = Pattern.compile("\\d+(\\.\\d+){0,3}");

	/** Where each launch's check says what it did; the game's own log is not open yet at this point. */
	private static Path logFile;

	@Override
	public void onPreLaunch() {
		try {
			logFile = FabricLoader.getInstance().getGameDir().resolve("sbbs-update.log");
			// Each launch starts a fresh page and keeps the one before as .old, so the file never grows.
			if (Files.isRegularFile(logFile)) {
				Files.move(logFile, logFile.resolveSibling("sbbs-update.log.old"), StandardCopyOption.REPLACE_EXISTING);
			}
			Files.writeString(logFile, "");
		} catch (Throwable noLog) {
			logFile = null;
		}
		try {
			run();
		} catch (Throwable failed) {
			// Never worth stopping the game for.
			note("stopped by an error: " + failed);
			java.io.StringWriter trace = new java.io.StringWriter();
			failed.printStackTrace(new java.io.PrintWriter(trace));
			note(trace.toString().strip());
			System.err.println("[sbbs] update check skipped: " + failed);
		}
	}

	/** One line in sbbs-update.log. Never anything about the player, and never the launch arguments. */
	private static void note(String line) {
		Path file = logFile;
		if (file == null) return;
		try {
			Files.writeString(file, java.time.LocalTime.now().withNano(0) + " " + line + "\n",
				StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
		} catch (IOException unwritable) {
			// A log that cannot be written is not worth a failure.
		}
	}

	/** Says why nothing is done and leaves. */
	private static void stop(String reason) {
		note("nothing to do: " + reason);
	}

	private static void run() throws Exception {
		FabricLoader loader = FabricLoader.getInstance();
		note("update check started (java " + System.getProperty("java.version") + ", "
			+ System.getProperty("os.name") + ")");
		if (loader.isDevelopmentEnvironment() || loader.getEnvironmentType() != EnvType.CLIENT) {
			stop("development environment or not a client");
			return;
		}
		var container = loader.getModContainer(MOD_ID).orElse(null);
		if (container == null) {
			stop("the mod's own container was not found");
			return;
		}
		if (!enabled(loader.getConfigDir().resolve("sbbs.json"))) {
			stop("\"Update on launch\" is off in the options");
			return;
		}

		var origin = container.getOrigin().getPaths();
		if (origin.size() != 1) {
			stop("the mod is loaded from " + origin.size() + " places, not one jar");
			return;
		}
		Path current = origin.get(0).toAbsolutePath().normalize();
		note("loaded from " + current);
		if (!Files.isRegularFile(current) || !current.getFileName().toString().endsWith(".jar")) {
			stop("that is not a jar file");
			return;
		}

		String installed = container.getMetadata().getVersion().getFriendlyString();
		int plus = installed.indexOf('+');
		if (plus < 0) {
			stop("the version " + installed + " has no game version after a +");
			return;
		}
		String suffix = installed.substring(plus);
		String installedNumber = installed.substring(0, plus);
		if (!VERSION.matcher(installedNumber).matches()) {
			stop("the version " + installedNumber + " is not a plain number");
			return;
		}
		note("installed version " + installed);

		Path gameDir = loader.getGameDir();
		Path stateFile = gameDir.resolve("sbbs-update.txt");

		HttpClient http = HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(5))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();
		note("asking GitHub for the latest release");
		JsonObject release = JsonParser.parseString(get(http,
			"https://api.github.com/repos/" + REPOSITORY + "/releases/latest")).getAsJsonObject();
		String tag = release.get("tag_name").getAsString();
		String number = tag.startsWith("v") ? tag.substring(1) : tag;
		note("latest release is " + tag);
		if (!VERSION.matcher(number).matches() || compare(number, installedNumber) <= 0) {
			Files.deleteIfExists(stateFile);
			stop("this version is already the newest");
			return;
		}

		String wanted = "sbbs-" + number + suffix + ".jar";
		JsonObject asset = null;
		JsonArray assets = release.getAsJsonArray("assets");
		for (JsonElement element : assets) {
			JsonObject candidate = element.getAsJsonObject();
			if (wanted.equals(candidate.get("name").getAsString())) asset = candidate;
		}
		if (asset == null) {
			stop("the release has no file named " + wanted);
			return;
		}
		URI url = URI.create(asset.get("browser_download_url").getAsString());
		if (!"https".equals(url.getScheme()) || !"github.com".equals(url.getHost())
			|| !url.getPath().startsWith("/" + REPOSITORY + "/releases/download/")) {
			stop("the file's address is not one of this project's releases: " + url);
			return;
		}
		long size = asset.get("size").getAsLong();
		if (size <= 0 || size > MAX_BYTES) {
			stop("the file's size is not acceptable: " + size);
			return;
		}
		String digest = asset.has("digest") && !asset.get("digest").isJsonNull() ? asset.get("digest").getAsString() : "";

		// Two tries at one version, then it is left to the chat notice: a swap that keeps failing
		// must not close the game at every launch.
		String attempt = number + suffix;
		int tries = 0;
		if (Files.isRegularFile(stateFile)) {
			String[] saved = Files.readString(stateFile).trim().split(" ");
			if (saved.length == 2 && saved[0].equals(attempt)) tries = Integer.parseInt(saved[1]);
		}
		if (tries >= 2) {
			stop("two attempts at " + attempt + " have already failed");
			return;
		}
		Files.writeString(stateFile, attempt + " " + (tries + 1));
		note("downloading " + wanted + " (" + size + " bytes), attempt " + (tries + 1));

		Path staging = gameDir.resolve("sbbs-update");
		Files.createDirectories(staging);
		Path part = staging.resolve(wanted + ".part");
		Path ready = staging.resolve(wanted);
		Window window = Window.open("SBBS " + number + " is available");
		try {
			window.status("Downloading SBBS " + number + "...", 0);
			download(http, url, part, size, window);
			window.status("Checking the download...", -1);
			verify(part, size, digest, number + suffix);
			note("download checked");
			window.status("Installing...", -1);
			Files.move(part, ready, StandardCopyOption.REPLACE_EXISTING);
			Path destination = current.resolveSibling(wanted);
			List<String> again = relaunchCommand(loader);
			note(again == null ? "no command to restart the game was worked out"
				: "the game will restart with " + (again.size() - 1) + " arguments");
			install(current, ready, destination, again);
			note("the new jar is waiting to replace the old one; the game closes now");
			Files.deleteIfExists(stateFile);
			window.status(again == null
				? "SBBS " + number + " is ready. The game closes now: start it again."
				: "SBBS " + number + " is ready. Restarting the game...", 100);
			Thread.sleep(2500);
		} catch (Throwable failed) {
			Files.deleteIfExists(part);
			window.close();
			throw failed;
		}
		window.close();
		Runtime.getRuntime().halt(0);
	}

	/**
	 * The command that starts this same game again, or null when it cannot be told: the java that runs
	 * it, its options and class path, the class that starts it and the arguments the launcher gave.
	 */
	private static List<String> relaunchCommand(FabricLoader loader) {
		try {
			String start = System.getProperty("sun.java.command", "").trim();
			String main = start.contains(" ") ? start.substring(0, start.indexOf(' ')) : start;
			String classPath = System.getProperty("java.class.path", "");
			if (main.isEmpty() || main.endsWith(".jar") || classPath.isEmpty()) return null;
			// Only a game that starts straight from its own main class can be started again from outside.
			// A launcher with its own entry point (Modrinth, Prism...) talks to the launcher that started it,
			// which stops listening when the game ends: started alone, the game would fail at once.
			if (!DIRECT_STARTS.contains(main)) {
				note("this launcher starts the game through " + main + ": it cannot be restarted from here");
				return null;
			}
			String executable = ProcessHandle.current().info().command().orElse(null);
			if (executable == null) {
				boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
				executable = Path.of(System.getProperty("java.home"), "bin", windows ? "javaw.exe" : "java").toString();
			}
			List<String> command = new ArrayList<>();
			command.add(executable);
			command.addAll(java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments());
			command.add("-cp");
			command.add(classPath);
			command.add(main);
			command.addAll(java.util.Arrays.asList(loader.getLaunchArguments(false)));
			return command;
		} catch (Throwable unknown) {
			return null;
		}
	}

	/**
	 * Puts the new jar where the old one is and, when there is a command for it, starts the game again.
	 * Systems that allow deleting a running jar do it now; Windows does it once the game has closed.
	 */
	private static void install(Path old, Path ready, Path destination, List<String> again) throws IOException {
		boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
		if (!windows) {
			Files.delete(old);
			Files.move(ready, destination, StandardCopyOption.REPLACE_EXISTING);
			if (again != null) {
				new ProcessBuilder(again).directory(Path.of("").toAbsolutePath().toFile())
					.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
			}
			return;
		}
		// A launch command can be longer than Windows lets one command line be, with the class path of
		// a big mod list. So the java options and the class path go in an argument file that java reads
		// itself (@file); the rest, which may hold the login of the player, stays off the disk.
		Path logFile = PreLaunchUpdate.logFile;
		String argLine = null;
		Path argFile = ready.resolveSibling("relaunch.args");
		if (again != null) {
			int cp = again.indexOf("-cp");
			if (cp < 1 || cp + 2 >= again.size()) throw new IOException("no class path to restart with");
			StringBuilder file = new StringBuilder();
			for (String option : again.subList(1, cp + 2)) file.append(argFileQuote(option)).append('\n');
			Files.write(argFile, file.toString().getBytes(nativeCharset()));
			StringBuilder line = new StringBuilder(windowsQuote("@" + argFile));
			for (String argument : again.subList(cp + 2, again.size())) line.append(' ').append(windowsQuote(argument));
			argLine = line.toString();
		}
		// The long values come first and only set variables. What waits for the game to close comes last.
		StringBuilder script = new StringBuilder();
		script.append("function D($s){[Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($s))}\n");
		script.append("$old=D '").append(b64(old.toString())).append("'\n");
		script.append("$ready=D '").append(b64(ready.toString())).append("'\n");
		script.append("$dest=D '").append(b64(destination.toString())).append("'\n");
		script.append("$log=D '").append(b64(logFile == null ? "" : logFile.toString())).append("'\n");
		script.append("function L($m){if($log){try{Add-Content -LiteralPath $log -Value ((Get-Date -Format HH:mm:ss)+' helper: '+$m) -Encoding UTF8}catch{}}}\n");
		if (again != null) {
			script.append("$exe=D '").append(b64(again.get(0))).append("'\n");
			script.append("$argline=D '").append(b64(argLine)).append("'\n");
			script.append("$dir=D '").append(b64(Path.of("").toAbsolutePath().toString())).append("'\n");
			script.append("$args1=D '").append(b64(argFile.toString())).append("'\n");
			script.append("$err=D '").append(b64(ready.resolveSibling("game-errors.txt").toString())).append("'\n");
		}
		script.append("L 'waiting for the game to close'\n");
		script.append("try{Wait-Process -Id ").append(ProcessHandle.current().pid()).append(" -Timeout 300 -ErrorAction Stop}catch{L ('wait: '+$_.Exception.Message)}\n");
		script.append("$gone=$false;for($i=0;$i -lt 40;$i++){try{Remove-Item -LiteralPath $old -Force -ErrorAction Stop;$gone=$true;break}catch{Start-Sleep 1}}\n");
		script.append("if(-not $gone){L 'the old jar could not be removed'}\n");
		script.append("if($gone){try{Move-Item -LiteralPath $ready -Destination $dest -Force -ErrorAction Stop;L 'new jar in place'}catch{L ('move: '+$_.Exception.Message);$gone=$false}}\n");
		if (again != null) {
			script.append("if($gone){try{$p=Start-Process -FilePath $exe -ArgumentList $argline -WorkingDirectory $dir -RedirectStandardError $err -PassThru -ErrorAction Stop;L ('game started, process '+$p.Id);Start-Sleep 10;if($p.HasExited){L ('the game stopped by itself, code '+$p.ExitCode)}else{L 'the game is running'}}catch{L ('start: '+$_.Exception.Message)}}\n");
			script.append("Remove-Item -LiteralPath $args1 -Force -ErrorAction SilentlyContinue\n");
		}
		// The script goes in through the pipe, which keeps it, and the launch arguments it may carry,
		// off the disk and out of a command line that has a length limit.
		Process helper = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
			"-ExecutionPolicy", "Bypass", "-Command", "-")
			.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
		byte[] bytes = script.toString().getBytes(StandardCharsets.US_ASCII);
		Thread writer = new Thread(() -> {
			try (var in = helper.getOutputStream()) {
				in.write(bytes);
			} catch (IOException closed) {
				// Seen below: the helper did not get it all.
			}
		}, "sbbs-update-helper");
		writer.setDaemon(true);
		writer.start();
		try {
			writer.join(8000);
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
		}
		if (writer.isAlive()) {
			// A helper left waiting would swap the jar and start the game after the player closes it.
			helper.destroyForcibly();
			throw new IOException("the helper did not take its script");
		}
	}

	/** One argument of a java argument file: in quotes, with \\ and \" escaped. */
	private static String argFileQuote(String value) {
		return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
	}

	/** The charset java reads an argument file in: the one of the system. */
	private static java.nio.charset.Charset nativeCharset() {
		try {
			return java.nio.charset.Charset.forName(System.getProperty("native.encoding", java.nio.charset.Charset.defaultCharset().name()));
		} catch (Exception unknown) {
			return java.nio.charset.Charset.defaultCharset();
		}
	}

	private static String b64(String text) {
		return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
	}

	/** One argument as Windows' command-line rules want it. */
	static String windowsQuote(String argument) {
		if (!argument.isEmpty() && argument.chars().noneMatch(ch -> ch == ' ' || ch == '\t' || ch == '"')) return argument;
		StringBuilder out = new StringBuilder("\"");
		int backslashes = 0;
		for (char ch : argument.toCharArray()) {
			if (ch == '\\') {
				backslashes++;
			} else if (ch == '"') {
				out.append("\\".repeat(backslashes * 2 + 1)).append('"');
				backslashes = 0;
			} else {
				out.append("\\".repeat(backslashes)).append(ch);
				backslashes = 0;
			}
		}
		return out.append("\\".repeat(backslashes * 2)).append('"').toString();
	}

	private static boolean enabled(Path config) {
		try {
			if (!Files.isRegularFile(config)) return true;
			try (Reader in = Files.newBufferedReader(config, StandardCharsets.UTF_8)) {
				JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
				JsonObject advanced = root.has("advanced") ? root.getAsJsonObject("advanced") : null;
				return advanced == null || !advanced.has("autoUpdate") || advanced.get("autoUpdate").getAsBoolean();
			}
		} catch (Exception unreadable) {
			return true;
		}
	}

	private static String get(HttpClient http, String address) throws IOException, InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(address))
			.timeout(Duration.ofSeconds(8))
			.header("User-Agent", MOD_ID)
			.header("Accept", "application/vnd.github+json")
			.GET().build();
		HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
		if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
		return response.body();
	}

	private static void download(HttpClient http, URI url, Path target, long size, Window window)
		throws IOException, InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(url)
			.timeout(Duration.ofSeconds(60))
			.header("User-Agent", MOD_ID)
			.GET().build();
		HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
		if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
		long total = 0;
		int shown = -1;
		byte[] buffer = new byte[65536];
		try (InputStream in = response.body(); var out = Files.newOutputStream(target)) {
			int read;
			while ((read = in.read(buffer)) > 0) {
				total += read;
				if (total > size) throw new IOException("larger than announced");
				out.write(buffer, 0, read);
				int percent = (int) (total * 100 / size);
				if (percent != shown) {
					shown = percent;
					window.status(null, percent);
				}
			}
		}
		if (total != size) throw new IOException("incomplete download");
	}

	private static void verify(Path jar, long size, String digest, String version) throws Exception {
		if (Files.size(jar) != size) throw new IOException("wrong size");
		if (digest.startsWith("sha256:")) {
			MessageDigest sha = MessageDigest.getInstance("SHA-256");
			try (InputStream in = Files.newInputStream(jar)) {
				byte[] buffer = new byte[16384];
				int read;
				while ((read = in.read(buffer)) > 0) sha.update(buffer, 0, read);
			}
			if (!HexFormat.of().formatHex(sha.digest()).equalsIgnoreCase(digest.substring(7))) {
				throw new IOException("checksum differs");
			}
		}
		try (ZipFile zip = new ZipFile(jar.toFile())) {
			ZipEntry entry = zip.getEntry("fabric.mod.json");
			if (entry == null) throw new IOException("not a mod");
			try (Reader in = new java.io.InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
				JsonObject meta = JsonParser.parseReader(in).getAsJsonObject();
				if (!MOD_ID.equals(meta.get("id").getAsString()) || !version.equals(meta.get("version").getAsString())) {
					throw new IOException("not the announced version");
				}
			}
		}
	}

	/** Positive when {@code a} is the newer of two dotted numbers. */
	static int compare(String a, String b) {
		String[] left = a.split("\\.");
		String[] right = b.split("\\.");
		for (int i = 0; i < Math.max(left.length, right.length); i++) {
			int x = i < left.length ? Integer.parseInt(left[i]) : 0;
			int y = i < right.length ? Integer.parseInt(right[i]) : 0;
			if (x != y) return Integer.compare(x, y);
		}
		return 0;
	}

	/** A small window with a message and a bar, shown only while something is being installed. */
	private static final class Window {
		private JFrame frame;
		private JLabel label;
		private JProgressBar bar;

		static Window open(String title) {
			Window window = new Window();
			boolean mac = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
			if (GraphicsEnvironment.isHeadless() || mac) return window;
			try {
				javax.swing.SwingUtilities.invokeAndWait(() -> {
					JFrame f = new JFrame(title);
					f.setUndecorated(true);
					JPanel panel = new JPanel(new BorderLayout(0, 10));
					panel.setBackground(new Color(0x14, 0x06, 0x0A));
					panel.setBorder(javax.swing.BorderFactory.createCompoundBorder(
						javax.swing.BorderFactory.createLineBorder(new Color(0xFF, 0x4D, 0x5E), 2),
						new EmptyBorder(16, 20, 16, 20)));
					JLabel heading = new JLabel("SkyBlock Better Stats", SwingConstants.CENTER);
					heading.setForeground(new Color(0xFF, 0x4D, 0x5E));
					heading.setFont(heading.getFont().deriveFont(Font.BOLD, 15f));
					window.label = new JLabel(" ", SwingConstants.CENTER);
					window.label.setForeground(Color.WHITE);
					window.bar = new JProgressBar(0, 100);
					window.bar.setForeground(new Color(0xFF, 0x4D, 0x5E));
					window.bar.setBackground(new Color(0x2A, 0x10, 0x16));
					window.bar.setBorderPainted(false);
					panel.add(heading, BorderLayout.NORTH);
					panel.add(window.label, BorderLayout.CENTER);
					panel.add(window.bar, BorderLayout.SOUTH);
					f.setContentPane(panel);
					f.setSize(420, 120);
					f.setLocationRelativeTo(null);
					f.setAlwaysOnTop(true);
					f.setVisible(true);
					window.frame = f;
				});
			} catch (Throwable noWindow) {
				window.frame = null;
			}
			return window;
		}

		/** A negative percentage means "no figure yet"; a null text keeps the one shown. */
		void status(String text, int percent) {
			if (frame == null) return;
			javax.swing.SwingUtilities.invokeLater(() -> {
				if (text != null) label.setText(text);
				bar.setIndeterminate(percent < 0);
				if (percent >= 0) bar.setValue(percent);
			});
		}

		void close() {
			if (frame == null) return;
			javax.swing.SwingUtilities.invokeLater(() -> frame.dispose());
		}
	}
}
