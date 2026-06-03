import { gql } from "@apollo/client";

export const GET_CHAPTER = gql`
  query GetChapter($id: String!) {
    chapter(id: $id) {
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
      characters {
        id
        novelId
        name
        traits
        backstory
        speechStyle
        isAlive
      }
    }
  }
`;
