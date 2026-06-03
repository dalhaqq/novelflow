import { gql } from "@apollo/client";

export const CREATE_NOVEL = gql`
  mutation CreateNovel($input: CreateNovelInput!) {
    createNovel(input: $input) {
      id
      title
      genre
      authorId
      status
      chapterCount
      createdAt
      updatedAt
    }
  }
`;

export const PUBLISH_NOVEL = gql`
  mutation PublishNovel($input: PublishNovelInput!) {
    publishNovel(input: $input) {
      id
      status
    }
  }
`;

export const UNPUBLISH_NOVEL = gql`
  mutation UnpublishNovel($input: UnpublishNovelInput!) {
    unpublishNovel(input: $input) {
      id
      status
    }
  }
`;

export const ARCHIVE_NOVEL = gql`
  mutation ArchiveNovel($input: PublishNovelInput!) {
    archiveNovel(input: $input) {
      id
      status
    }
  }
`;
