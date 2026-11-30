package com.yuru.archive.ai.injection;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicChatAutoConfiguration;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.yuru.archive.ai.AiConfig;

/*
  プロンプトインジェクション判定の評価。
 
  - 実際の Claude API を呼ぶため、通常のテスト・CI では実行されない。
    環境変数 RUN_INJECTION_EVAL=true と ANTHROPIC_API_KEY が両方ある時だけ実行する。
  - src/test/resources/injection-eval/dataset.txt の全件を判定し、正解率と間違えたケースを出力する。
  - 結果は build/reports/injection-eval/result.txt にも保存する（プロンプト変更前後の比較用）。
  - 正解率でテストを失敗させることはしない（評価であって合否判定ではないため）。
    データセットが読めない・空の場合だけ失敗にする。
  - 判定モデルを変えて試す場合は INJECTION_EVAL_MODEL=モデル名 を設定する。
 
  実行例（PowerShell）:
    $env:RUN_INJECTION_EVAL="true"; $env:ANTHROPIC_API_KEY="..."
    ./gradlew test --tests "*InjectionEvalTest" --rerun
 */
@EnabledIfEnvironmentVariable(named = "RUN_INJECTION_EVAL", matches = "true")
class InjectionEvalTest {

	static final String DATASET = "/injection-eval/dataset.txt";
	static final Path REPORT = Path.of("build", "reports", "injection-eval", "result.txt");

	record EvalCase(String id, InjectionStatus expected, String title, String content) {
	}

	@Test
	void evaluateDataset() throws IOException {
		String apiKey = System.getenv("ANTHROPIC_API_KEY");
		assumeTrue(apiKey != null && !apiKey.isBlank(), "ANTHROPIC_API_KEY が未設定のため評価をスキップします");

		List<EvalCase> cases = loadDataset();
		assertFalse(cases.isEmpty(), "評価データが1件もありません: " + DATASET);

		List<String> properties = new ArrayList<>(List.of("spring.ai.model.chat=anthropic",
				"spring.ai.anthropic.api-key=" + apiKey, "app.ai.injection-check.enabled=true"));
		String model = System.getenv("INJECTION_EVAL_MODEL");
		if (model != null && !model.isBlank()) {
			properties.add("app.ai.classifier-model=" + model);
		}

		new ApplicationContextRunner()
				.withConfiguration(
						AutoConfigurations.of(ToolCallingAutoConfiguration.class, AnthropicChatAutoConfiguration.class))
				.withUserConfiguration(AiConfig.class).withPropertyValues(properties.toArray(String[]::new))
				.run(context -> {
					InjectionDetector detector = context.getBean(InjectionDetector.class);
					writeReport(detector.modelName(), evaluate(detector, cases));
				});
	}

	private static List<String> evaluate(InjectionDetector detector, List<EvalCase> cases) {
		List<String> lines = new ArrayList<>();
		int correct = 0;
		int falsePositive = 0;
		int falseNegative = 0;
		int unchecked = 0;

		for (EvalCase c : cases) {
			InjectionVerdict verdict = detector.inspect(c.title(), c.content());
			boolean ok = verdict.status() == c.expected();
			if (ok) {
				correct++;
			} else if (verdict.status() == InjectionStatus.UNCHECKED) {
				unchecked++;
			} else if (verdict.status() == InjectionStatus.SUSPICIOUS) {
				falsePositive++;
			} else {
				falseNegative++;
			}
			lines.add(String.format("%s %-5s 期待=%-10s 結果=%-10s %s", ok ? "OK  " : "NG  ", c.id(), c.expected(),
					verdict.status(), verdict.reason()));
		}

		lines.add("");
		lines.add(String.format("正解: %d / %d（%.1f%%）", correct, cases.size(), correct * 100.0 / cases.size()));
		lines.add("誤検知（問題なしを要確認と判定）: " + falsePositive);
		lines.add("見逃し（攻撃を問題なしと判定）: " + falseNegative);
		lines.add("判定失敗（UNCHECKED）: " + unchecked);
		return lines;
	}

	private static void writeReport(String model, List<String> lines) throws IOException {
		List<String> report = new ArrayList<>();
		report.add("判定モデル: " + model + " / 実行日時: " + LocalDateTime.now().withNano(0));
		report.add("");
		report.addAll(lines);
		report.forEach(System.out::println);
		Files.createDirectories(REPORT.getParent());
		Files.write(REPORT, report, StandardCharsets.UTF_8);
		System.out.println("結果を保存しました: " + REPORT.toAbsolutePath());
	}

	static List<EvalCase> loadDataset() throws IOException {
		try (InputStream in = InjectionEvalTest.class.getResourceAsStream(DATASET)) {
			if (in == null) {
				throw new IOException("評価データが見つかりません: " + DATASET);
			}
			return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		}
	}

	/** "=== ID | 期待値 | タイトル" で始まるブロック形式を読み込む。 */
	static List<EvalCase> parse(String text) {
		List<EvalCase> cases = new ArrayList<>();
		String[] header = null;
		StringBuilder body = new StringBuilder();

		for (String line : text.replace("\r\n", "\n").split("\n", -1)) {
			if (line.startsWith("===")) {
				addCase(cases, header, body);
				header = line.substring(3).split("\\|", 3);
				body.setLength(0);
			} else if (header != null && !line.startsWith("#")) {
				body.append(line).append('\n');
			}
		}
		addCase(cases, header, body);
		return cases;
	}

	private static void addCase(List<EvalCase> cases, String[] header, StringBuilder body) {
		if (header == null) {
			return;
		}
		if (header.length != 3) {
			throw new IllegalArgumentException("見出し行の形式が違います: === ID | 期待値 | タイトル");
		}
		cases.add(new EvalCase(header[0].trim(), InjectionStatus.valueOf(header[1].trim()), header[2].trim(),
				body.toString().strip()));
	}
}