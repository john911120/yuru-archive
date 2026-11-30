package com.yuru.archive.question;

/*
  質問のタイトル・本文が作成または修正された時に発行するイベント。
  非同期処理へ渡すため、エンティティではなく ID だけを持つ。
  （非同期スレッドにはログイン情報が引き継がれないため、userId もここで渡す）
 */
public record QuestionContentChangedEvent(Long questionId, Long userId) {

}
