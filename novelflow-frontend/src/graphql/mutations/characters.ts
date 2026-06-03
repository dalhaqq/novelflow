import { gql } from "@apollo/client";

export const ADD_CHARACTER = gql`
  mutation AddCharacter($input: AddCharacterInput!) {
    addCharacter(input: $input) {
      id
      novelId
      name
      traits
      backstory
      speechStyle
      isAlive
    }
  }
`;

export const KILL_CHARACTER = gql`
  mutation KillCharacter($input: KillCharacterInput!) {
    killCharacter(input: $input) {
      id
      status
    }
  }
`;
