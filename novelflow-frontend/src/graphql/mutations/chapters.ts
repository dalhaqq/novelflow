import { gql } from "@apollo/client";

export const ADD_CHAPTER = gql`
  mutation AddChapter($input: AddChapterInput!) {
    addChapter(input: $input) {
      id
      novelId
      orderIndex
      title
      content
      status
      summary
      isSummarized
      createdAt
      updatedAt
    }
  }
`;

export const GENERATE_CHAPTER = gql`
  mutation GenerateChapter($input: GenerateChapterInput!) {
    generateChapter(input: $input) {
      id
      status
    }
  }
`;
