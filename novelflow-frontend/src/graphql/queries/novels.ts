import { gql } from "@apollo/client";

export const GET_NOVELS = gql`
  query GetNovels($first: Int, $after: String) {
    novels(first: $first, after: $after) {
      edges {
        node {
          id
          title
          genre
          authorId
          status
          chapterCount
          createdAt
          updatedAt
        }
        cursor
      }
      pageInfo {
        hasNextPage
        hasPreviousPage
        startCursor
        endCursor
      }
      totalCount
    }
  }
`;

export const GET_NOVEL = gql`
  query GetNovel($id: String!) {
    novel(id: $id) {
      id
      title
      genre
      authorId
      status
      chapterCount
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
      chapters {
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
  }
`;

export const GET_EVENT_LOG = gql`
  query GetEventLog($aggregateId: String!, $first: Int!, $after: String) {
    eventLog(aggregateId: $aggregateId, first: $first, after: $after) {
      edges {
        node {
          eventId
          aggregateId
          eventType
          version
          data
          createdAt
        }
        cursor
      }
      pageInfo {
        hasNextPage
        hasPreviousPage
        startCursor
        endCursor
      }
      totalCount
    }
  }
`;
