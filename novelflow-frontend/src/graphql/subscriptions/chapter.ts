import { gql } from "@apollo/client";

export const CHAPTER_TEXT_STREAM = gql`
  subscription ChapterTextStream($chapterId: String!) {
    chapterTextStream(chapterId: $chapterId)
  }
`;

export const CHAPTER_STATUS_CHANGED = gql`
  subscription ChapterStatusChanged($chapterId: String!) {
    chapterStatusChanged(chapterId: $chapterId) {
      chapterId
      status
    }
  }
`;
